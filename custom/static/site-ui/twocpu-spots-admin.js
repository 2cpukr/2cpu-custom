"use strict";

// 관리자 "배너 판매"(custom/templates/admin/twocpu/spots.html): 승인·거절, 입금 확인, 내리기, 환불, 세금계산서, 광고 상품.
(() => {
    const request = window.adminApi.client("../api/admin/twocpu/spots");
    const find = selector => document.querySelector(selector);
    const post = (path, json) => request(path, { method: "POST", ...(json ? { json } : {}) });
    /** 신청한 그림이나, 나오고 있는 광고의 바꿀 그림. */
    const reviewed = button => `items/${button.dataset.id}${button.dataset.change === "true" ? "/picture" : ""}`;

    for (const button of document.querySelectorAll(".approve-item")) {
        button.addEventListener("click", async () => {
            button.disabled = true;
            try {
                await post(`${reviewed(button)}/approve`);
                window.adminNotice.reloadWith(`승인했습니다. (${button.dataset.said})`);
            } catch (error) {
                button.disabled = false;
                window.adminNotice.show(error.message);
            }
        });
    }

    const refuse = find("#refuse-form");
    let refused = null;
    for (const button of document.querySelectorAll(".refuse-item")) {
        button.addEventListener("click", () => {
            refuse.reset();
            refused = button;
            find("#refuse-said").textContent = button.dataset.said;
            find("#refuse-errors").hidden = true;
            window.adminDialogs.open(find("#refuse-dialog"));
        });
    }
    window.adminApi.saveForm(refuse, {
        button: find("#refuse-submit"),
        errors: find("#refuse-errors"),
        labels: { reason: "까닭" },
        send: () => post(`${reviewed(refused)}/refuse`, { reason: refuse.elements.reason.value }),
        done: () => "거절했습니다."
    });

    window.adminDialogs.confirmEach({
        buttons: ".confirm-order",
        dialog: find("#confirm-dialog"),
        name: find("#confirm-said"),
        nameKey: "said",
        errors: find("#confirm-errors"),
        confirm: find("#confirm-submit"),
        action: id => post(`orders/${id}/confirm`),
        doneMessage: () => "입금을 확인했습니다. 배너는 시작하는 날에 나갑니다."
    });
    window.adminDialogs.confirmEach({
        buttons: ".stop-item",
        dialog: find("#stop-dialog"),
        name: find("#stop-said"),
        nameKey: "said",
        opening: button => {
            find("#stop-refund").textContent = button.dataset.refund;
        },
        errors: find("#stop-errors"),
        confirm: find("#stop-submit"),
        action: id => post(`items/${id}/stop`),
        doneMessage: () => "광고를 내렸습니다."
    });

    window.adminDialogs.confirmEach({
        buttons: ".refund-item",
        dialog: find("#refund-dialog"),
        name: find("#refund-said"),
        nameKey: "said",
        errors: find("#refund-errors"),
        confirm: find("#refund-submit"),
        action: id => post(`items/${id}/refund`),
        doneMessage: () => "돈을 돌려보냈다고 적었습니다."
    });

    // 사업자등록번호와 이메일은 누를 때 읽음(감사 로그에 남음).
    window.adminDialogs.confirmEach({
        buttons: ".issue-tax",
        dialog: find("#tax-dialog"),
        middle: true, // 홈택스에 옮겨 적는 동안 보는 창
        opening: async button => {
            const errors = find("#tax-errors");
            const parts = ["#tax-business", "#tax-email", "#tax-depositor", "#tax-amount"].map(find);
            parts.forEach(part => {
                part.textContent = "";
            });
            try {
                const tax = await post(`orders/${button.dataset.id}/tax/view`);
                [tax.businessNo, tax.email, tax.depositor, `${tax.amount.toLocaleString("ko-KR")}원`].forEach((value, i) => {
                    parts[i].textContent = value;
                });
            } catch (error) {
                window.adminApi.showErrors(errors, error);
            }
        },
        errors: find("#tax-errors"),
        confirm: find("#tax-submit"),
        action: id => post(`orders/${id}/tax`),
        doneMessage: () => "세금계산서를 발행했다고 적었습니다."
    });

    const place = find("#place-form").elements;
    place.groupId.addEventListener("change", () => {
        const { name, width, height } = place.groupId.selectedOptions[0].dataset;
        if (!place.name.value && name) {
            place.name.value = name;
            place.width.value = width;
            place.height.value = height;
        }
    });
    window.adminDialogs.editor({
        dialog: find("#place-dialog"),
        title: find("#place-title"),
        titles: { create: "상품 더하기", edit: "상품 수정" },
        createButton: "#open-place",
        editButtons: ".edit-place",
        errors: find("#place-errors"),
        submit: find("#place-submit"),
        labels: { groupId: "배너 그룹", name: "상품 이름", width: "그림 너비", height: "그림 높이", weekWon: "1주 값", seats: "번갈아 나올 광고" },
        fill: (fields, data) => {
            fields.seats.value = data?.seats ?? 4;
            fields.open.value = data?.open ?? "true";
            if (data) {
                fields.groupId.value = data.group;
                fields.name.value = data.name;
                fields.width.value = data.width;
                fields.height.value = data.height;
                fields.weekWon.value = data.won;
            }
        },
        save: (id, fields) => {
            const number = field => field.value === "" ? null : Number(field.value);
            return post(id ? `places/${id}` : "places", {
                groupId: number(fields.groupId),
                name: fields.name.value,
                width: number(fields.width),
                height: number(fields.height),
                weekWon: number(fields.weekWon),
                seats: number(fields.seats),
                open: fields.open.value === "true"
            });
        },
        doneMessage: fields => `${fields.name.value} 상품을 저장했습니다.`
    });
})();
