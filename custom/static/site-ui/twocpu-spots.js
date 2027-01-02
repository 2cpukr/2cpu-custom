"use strict";

// 배너 광고 신청(templates/spots/apply.html): 광고 여러 개를 한 번에. 광고마다 <template id="spot-one">을 하나씩 만들고 한 번에 하나만
// 펼칩니다. 달력의 날짜는 모두 "2027-01-04" 모양의 글자로 다뤄 브라우저의 시간대와 상관없습니다.
(() => {
    const form = document.getElementById("spot-form");
    if (!form) {
        return;
    }
    const { clear, tell, pictures, send } = window.twocpuSpots;
    const list = document.getElementById("spot-list");
    const model = document.getElementById("spot-one");
    const add = document.getElementById("spot-add");
    const { first, last, done } = form.dataset;
    const most = Number(form.dataset.most);
    const ads = [];
    let made = 0;

    const DAYS = "일월화수목금토";
    const won = value => `${value.toLocaleString("ko-KR")}원`;
    const at = day => new Date(`${day}T00:00:00Z`);
    const text = date => date.toISOString().slice(0, 10);
    const plus = (day, count) => text(new Date(at(day).getTime() + count * 86400000));
    const short = day => day.slice(5);

    /** 광고 하나의 칸들과 지금 고른 값. */
    const build = start => {
        const node = model.content.cloneNode(true).firstElementChild;
        const key = ++made;
        for (const each of node.querySelectorAll("[id], [for], [aria-controls], [aria-describedby]")) {
            for (const name of ["id", "for", "aria-controls", "aria-describedby"]) {
                if (each.hasAttribute(name)) {
                    each.setAttribute(name, `${each.getAttribute(name)}-${key}`);
                }
            }
        }
        const find = selector => node.querySelector(selector);
        const place = find("select");
        const weeks = [...node.querySelectorAll("[data-weeks]")];
        weeks.forEach(box => {
            box.name = `weeks-${key}`;
        });
        const days = find("[data-days]");
        const ad = { node, start: start.first, earliest: start.again ? start.first : first, again: start.again || "", month: "" };
        const choice = () => place.selectedOptions[0].dataset;
        const count = () => Number(weeks.find(box => box.checked).value);
        const full = () => new Set(choice().full ? choice().full.split(",") : []);
        const end = () => plus(ad.start, count() * 7 - 1);
        const fits = (day, taken = full()) => day >= ad.earliest && day <= last
            && Array.from({ length: count() * 7 }, (_, i) => plus(day, i)).every(each => !taken.has(each));
        ad.won = () => Number(choice().won) * count();

        const drawDays = () => {
            const taken = full();
            const [year, month] = ad.month.split("-").map(Number);
            find("[data-month]").textContent = `${year}년 ${month}월`;
            const head = [...DAYS].map(name => {
                const cell = document.createElement("i");
                cell.textContent = name;
                return cell;
            });
            const day1 = `${ad.month}-01`;
            const blanks = Array.from({ length: at(day1).getUTCDay() }, () => document.createElement("s"));
            const cells = [];
            for (let day = day1; day.startsWith(ad.month); day = plus(day, 1)) {
                const cell = document.createElement("button");
                cell.type = "button";
                cell.textContent = Number(day.slice(8));
                cell.dataset.day = day;
                cell.disabled = day < ad.earliest || day > last || taken.has(day);
                cell.toggleAttribute("data-full", taken.has(day));
                cell.toggleAttribute("data-on", day >= ad.start && day <= end());
                cell.setAttribute("aria-label", `${month}월 ${Number(day.slice(8))}일${taken.has(day) ? ", 고를 수 없음" : ""}`);
                cell.setAttribute("aria-pressed", String(day === ad.start));
                cells.push(cell);
            }
            days.replaceChildren(...head, ...blanks, ...cells);
            find("[data-turn='-1']").disabled = ad.month <= ad.earliest.slice(0, 7);
            find("[data-turn='1']").disabled = ad.month >= last.slice(0, 7);
        };

        const draw = () => {
            const named = day => `${short(day)}(${DAYS[at(day).getUTCDay()]})`;
            find("[data-period]").textContent = `${named(ad.start)} ~ ${named(end())}`;
            find("[data-line-name]").textContent = choice().name;
            find("[data-line-period]").textContent = `${short(ad.start)} ~ ${short(end())}, ${count()}주`;
            find("[data-line-won]").textContent = won(ad.won());
            const preview = find("[data-preview]");
            const thumb = find("[data-thumb]");
            thumb.hidden = preview.hidden;
            if (!preview.hidden) {
                thumb.src = preview.src;
                thumb.width = Number(choice().width);
            }
            drawDays();
            total();
        };

        /** 고른 날이 안 되면 그 뒤(없으면 처음)에서 되는 첫날로 옮깁니다. */
        const settle = () => {
            const taken = full();
            const from = ad.start < ad.earliest ? ad.earliest : ad.start;
            let day = from;
            while (day <= last && !fits(day, taken)) {
                day = plus(day, 1);
            }
            if (day > last) {
                for (day = ad.earliest; day < from && !fits(day, taken); day = plus(day, 1)) {
                    // 되는 날까지 넘김
                }
            }
            const none = !fits(day, taken);
            clear(place.closest("div"));
            if (none) {
                tell(node, "startsOn", "이 기간만큼 빈 날이 없습니다. 기간이나 자리를 바꿔 주세요.");
                day = from;
            }
            ad.start = day;
            ad.month = day.slice(0, 7);
            draw();
        };

        const showSizes = () => {
            find("[id^='spot-note']").textContent = `${choice().sizes}, ${Math.floor(form.dataset.maxBytes / 1048576)}MB까지. PNG, JPEG, GIF, WebP.`;
        };

        ad.open = open => node.toggleAttribute("data-open", open);
        ad.write = (data, i) => {
            const put = (name, value) => data.append(`items[${i}].${name}`, value);
            put("spotId", place.value);
            put("startsOn", ad.start);
            put("weeks", count());
            if (ad.again) {
                put("again", ad.again);
            }
            const file = find("input[type=file]").files[0];
            if (file) {
                put("file", file);
            }
            put("linkUrl", find("[name=linkUrl]").value);
            put("imageAlt", find("[name=imageAlt]").value);
        };

        place.addEventListener("change", () => {
            // 크기가 다른 자리로 바꾸면 그림을 다시 고름.
            const { width, height } = choice();
            if (`${width}×${height}` !== ad.size) {
                find("input[type=file]").value = "";
                find("[data-preview]").hidden = true;
                find("[data-pick]").textContent = "그림 고르기";
            }
            ad.size = `${width}×${height}`;
            showSizes();
            settle();
        });
        weeks.forEach(box => box.addEventListener("change", settle));
        days.addEventListener("click", event => {
            const day = event.target.dataset?.day;
            if (!day) {
                return;
            }
            clear(place.closest("div"));
            if (fits(day)) {
                ad.start = day;
                draw();
                days.querySelector(`[data-day="${day}"]`).focus();
            } else {
                tell(node, "startsOn", `${short(day)}부터 ${count()}주는 그 사이에 찬 날이 있습니다.`);
            }
        });
        for (const turn of node.querySelectorAll("[data-turn]")) {
            turn.addEventListener("click", () => {
                const month = at(`${ad.month}-01`);
                month.setUTCMonth(month.getUTCMonth() + Number(turn.dataset.turn));
                ad.month = text(month).slice(0, 7);
                drawDays();
            });
        }
        find("[data-open]").addEventListener("click", () => unfold(ad));
        for (const remove of node.querySelectorAll("[data-remove]")) {
            remove.addEventListener("click", () => {
                ads.splice(ads.indexOf(ad), 1);
                node.remove();
                unfold(ads.find(each => each.node.hasAttribute("data-open")) || ads.at(-1));
            });
        }
        pictures(node, Number(form.dataset.maxBytes),
            () => ({ width: Number(choice().width), height: Number(choice().height), sizes: choice().sizes }), draw);

        if (start.spot) {
            place.value = start.spot;
        }
        ad.size = `${choice().width}×${choice().height}`;
        if (start.url) {
            const preview = find("[data-preview]");
            preview.src = start.url;
            preview.width = Number(choice().width);
            preview.hidden = false;
            find("[data-pick]").textContent = "바꾸기";
        }
        find("[name=linkUrl]").value = start.link || "";
        find("[name=imageAlt]").value = start.alt || "";
        showSizes();
        ads.push(ad);
        list.append(node);
        window.javaboardFolds(node);
        settle();
        return ad;
    };

    function unfold(ad) {
        ads.forEach(each => each.open(each === ad));
        list.toggleAttribute("data-single", ads.length === 1);
        add.disabled = ads.length >= most;
        total();
    }

    function total() {
        document.getElementById("spot-count").textContent = `광고 ${ads.length}개`;
        document.getElementById("spot-total").textContent = won(ads.reduce((sum, ad) => sum + ad.won(), 0));
    }

    for (const start of form.querySelectorAll(".spot-start")) {
        build(start.dataset);
    }
    unfold(ads[0]);

    add.addEventListener("click", () => {
        const ad = build({ first });
        unfold(ad);
        ad.node.querySelector("select").focus();
    });

    const tax = document.getElementById("spot-tax");
    const taxTo = document.getElementById("spot-tax-to");
    const showTax = () => {
        taxTo.hidden = !tax.checked;
    };
    tax.addEventListener("change", showTax);
    window.addEventListener("pageshow", showTax);

    form.addEventListener("submit", event => {
        event.preventDefault();
        const data = new FormData();
        data.append("_csrf", form.elements._csrf.value);
        ads.forEach((ad, i) => ad.write(data, i));
        data.append("total", ads.reduce((sum, ad) => sum + ad.won(), 0));
        data.append("depositor", form.elements.depositor.value);
        if (tax.checked) {
            data.append("tax", "true");
            data.append("businessNo", form.elements.businessNo.value);
            data.append("taxEmail", form.elements.taxEmail.value);
        }
        let opened = false;
        send(form, data, {
            place: (name, why) => {
                const item = name.match(/^items\[(\d+)]\.(.+)$/);
                if (!item) {
                    return tell(taxTo.closest("form"), name, why);
                }
                const ad = ads[Number(item[1])];
                if (!opened) {
                    opened = true;
                    unfold(ad);
                }
                return tell(ad.node, item[2], why);
            },
            done: () => {
                window.javaboardToastNext("신청했습니다. 확인한 뒤 쪽지로 알려 드립니다.");
                location.assign(done);
            }
        });
    });
})();
