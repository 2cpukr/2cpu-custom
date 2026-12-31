"use strict";

// 관리자 "장터 판매자"(custom/templates/admin/twocpu/sellers.html): 신청 승인·거절, 판매자 넣기·빼기.
(() => {
    const request = window.adminApi.client("../api/admin/twocpu/sellers");
    const find = selector => document.querySelector(selector);
    const number = value => Number(value).toLocaleString("ko-KR");
    const post = (path, json) => request(path, { method: "POST", ...(json ? { json } : {}) });

    // 승인은 한 번 눌러 끝남(잘못 눌렀으면 아래 "빼기").
    for (const button of document.querySelectorAll(".approve-request")) {
        button.addEventListener("click", async () => {
            button.disabled = true;
            try {
                await post(`${button.dataset.id}/approve`);
                window.adminNotice.reloadWith(`${button.dataset.name} 회원을 판매자로 승인했습니다.`);
            } catch (error) {
                button.disabled = false;
                window.adminNotice.show(error.message);
            }
        });
    }

    window.adminDialogs.confirmEach({
        buttons: ".refuse-request",
        dialog: find("#refuse-dialog"),
        name: find("#refuse-name"),
        nameKey: "name",
        errors: find("#refuse-errors"),
        confirm: find("#refuse-submit"),
        action: id => post(`${id}/refuse`),
        doneMessage: name => `${name} 회원의 신청을 거절했습니다.`
    });
    window.adminDialogs.confirmEach({
        buttons: ".remove-seller",
        dialog: find("#remove-dialog"),
        name: find("#remove-name"),
        nameKey: "name",
        opening: button => {
            const { tokens, refund } = button.dataset;
            const left = find("#remove-tokens");
            left.hidden = Number(tokens) === 0;
            left.textContent = `남은 토큰 ${number(tokens)}개는 쓸 수 없게 됩니다. 규칙대로 돌려줄 돈은 ${number(refund)}원입니다.`;
        },
        errors: find("#remove-errors"),
        confirm: find("#remove-submit"),
        action: id => post(`${id}/remove`),
        doneMessage: name => `${name} 회원을 판매자에서 뺐습니다.`
    });

    const add = find("#add-form");
    find("#open-add")?.addEventListener("click", () => {
        add.reset();
        find("#add-errors").hidden = true;
        window.adminDialogs.open(find("#add-dialog"));
    });
    window.adminApi.saveForm(add, {
        button: find("#add-submit"),
        errors: find("#add-errors"),
        labels: { nickname: "닉네임" },
        send: async () => {
            const nickname = add.elements.nickname.value.trim();
            await post("", { nickname });
            return nickname;
        },
        done: nickname => `${nickname} 회원을 판매자로 넣었습니다.`
    });
})();
