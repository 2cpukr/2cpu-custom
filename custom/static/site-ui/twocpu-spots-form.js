"use strict";

// 광고의 그림, 링크, 설명을 적는 칸들(templates/spots/parts.html, pictureFields)과 그것을 보내는 일. 잘못은 그 칸 아래에 적습니다.
// "내 광고"의 그림 바꾸기는 여기에서 끝나고, 신청 화면은 twocpu-spots.js가 이것을 씁니다.
(() => {
    const clear = root => root.querySelectorAll("[data-error]").forEach(line => {
        line.hidden = true;
        line.textContent = "";
        mark(line);
    });

    /** 줄 바로 위의 칸(고르는 단추들이면 그 묶음). 화면 전체의 잘못(data-error="")에는 칸이 없습니다. */
    const boxOf = line => {
        for (let part = line.dataset.error && line.previousElementSibling; part; part = part.previousElementSibling) {
            const box = part.matches("fieldset, input, select") ? part : part.querySelector("input:not([type=hidden]), select");
            if (box) {
                return box;
            }
        }
        return null;
    };

    /** 잘못이 적힌 줄의 칸을 빨갛게, 줄이 비면 도로. 까닭은 커서가 있는 칸 밑의 상자로 보입니다(javaboard field-refusals.js). */
    let lines = 0;
    const mark = line => {
        const box = boxOf(line);
        if (box) {
            line.id ||= `spot-error-${++lines}`;
            const others = (box.getAttribute("aria-describedby") ?? "").split(" ").filter(id => id && id !== line.id);
            box.setAttribute("aria-describedby", [...line.hidden ? [] : [line.id], ...others].join(" "));
            box.setAttribute("aria-invalid", String(!line.hidden));
        }
    };

    /** name의 칸 아래에 적습니다. 그런 칸이 없으면 false. */
    const tell = (root, name, text) => {
        const line = [...root.querySelectorAll("[data-error]")].find(each => each.dataset.error.split(" ").includes(name));
        if (!line) {
            return false;
        }
        line.textContent = text;
        line.hidden = !text;
        mark(line);
        return true;
    };

    const read = file => new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(reader.result);
        reader.onerror = () => reject(reader.error);
        reader.readAsDataURL(file);
    });

    const loaded = url => new Promise((resolve, reject) => {
        const image = new Image();
        image.onload = () => resolve(image);
        image.onerror = reject;
        image.src = url;
    });

    /**
     * 그림 고르기: 크기를 살펴 맞으면 그 자리에 보이고, 아니면 까닭을 적습니다.
     * size()는 자리의 { width, height, sizes }, done은 그림이 바뀐 뒤에 부름.
     */
    const pictures = (root, maxBytes, size, done = () => {}) => {
        const box = root.querySelector("input[type=file]");
        const shown = root.querySelector("[data-preview]");
        const pick = root.querySelector("[data-pick]");
        let turn = 0;
        const refuse = text => {
            box.value = "";
            tell(root, "file", text);
        };
        box.addEventListener("change", async () => {
            const file = box.files[0];
            const mine = ++turn;
            if (!file) {
                return;
            }
            tell(root, "file", "");
            if (file.size > maxBytes) {
                refuse(`그림은 ${Math.floor(maxBytes / 1048576)}MB까지 올릴 수 있습니다.`);
                return;
            }
            try {
                const url = await read(file);
                const image = await loaded(url);
                if (mine !== turn) {
                    return;
                }
                const { width, height, sizes } = size();
                if (width && (image.naturalWidth < width || Math.abs(image.naturalWidth / image.naturalHeight / (width / height) - 1) > 0.02)) {
                    refuse(`그림 크기를 ${sizes}로 맞춰 주세요. 고른 그림은 ${image.naturalWidth}×${image.naturalHeight}px입니다.`);
                    return;
                }
                shown.src = url;
                shown.width = width || image.naturalWidth;
                shown.hidden = false;
                pick.textContent = "바꾸기";
                done();
            } catch {
                if (mine === turn) {
                    refuse("PNG, JPEG, GIF, WebP 그림만 올릴 수 있습니다.");
                }
            }
        });
    };

    /** 보냅니다. 되면 done(), 아니면 칸마다 잘못을 적습니다(place가 그 칸을 찾음). */
    const send = async (form, data, { place, done }) => {
        const button = form.querySelector("button[type=submit]");
        const whole = text => tell(form, "", text);
        clear(form);
        button.disabled = true;
        try {
            const response = await fetch(form.action, {
                method: "POST",
                body: data,
                credentials: "same-origin",
                headers: { Accept: "application/json" }
            });
            if (response.ok && !response.redirected) {
                done();
                return;
            }
            const problem = await response.json().catch(() => null);
            button.disabled = false;
            const wrong = Object.entries(problem?.errors || {}).filter(([name, texts]) => !place(name, [texts].flat()[0]));
            if (!problem?.errors || wrong.length > 0) {
                whole(wrong.length > 0 ? [wrong[0][1]].flat()[0] : problem?.detail || "보내지 못했습니다. 로그인이 끝났으면 다시 로그인해 주세요.");
            }
            const first = form.querySelector("[data-error]:not([hidden])");
            const box = first && boxOf(first);
            (box ?? first)?.scrollIntoView({ block: "center" });
            (box?.matches("fieldset") ? box.querySelector("input:checked") : box)?.focus({ preventScroll: true });
        } catch {
            button.disabled = false;
            whole("보내지 못했습니다. 인터넷 연결을 확인해 주세요.");
        }
    };

    window.twocpuSpots = { clear, tell, pictures, send };

    for (const form of document.querySelectorAll(".spot-change")) {
        const { width, height, maxBytes, sizes, done } = form.dataset;
        pictures(form, Number(maxBytes), () => ({ width: Number(width), height: Number(height), sizes }));
        form.addEventListener("submit", event => {
            event.preventDefault();
            send(form, new FormData(form), {
                place: (name, text) => tell(form, name, text),
                done: () => {
                    window.javaboardToastNext(done);
                    location.reload();
                }
            });
        });
    }
})();
