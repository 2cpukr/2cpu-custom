"use strict";

// 관리자 "장터 토큰"(custom/templates/admin/twocpu/tokens.html): 토큰 주기·빼기, 안 맞은 입금의 회원 고르기와 빼기, 입금 확인, 기한이 지난 신청 빼기, 광고 내리기.
(() => {
    const request = window.adminApi.client("../api/admin/twocpu/tokens");
    const find = selector => document.querySelector(selector);
    const number = value => value.toLocaleString("ko-KR");
    const post = (path, json) => request(path, { method: "POST", ...(json ? { json } : {}) });

    /** 칸에 적은 토큰: 1 이상의 정수가 아니면 보내지 않음. */
    function tokens(box) {
        const value = Number(box.value);
        if (!Number.isInteger(value) || value < 1) {
            throw { status: 400, message: "토큰은 1 이상의 숫자로 적어 주세요." };
        }
        return value;
    }

    const grant = find("#grant-form");
    const taking = () => grant.elements.side.value === "take";
    const nameGrant = () => {
        find("#grant-submit").textContent = taking() ? "빼기" : "주기";
    };
    grant.addEventListener("change", nameGrant);
    find("#open-grant").addEventListener("click", () => {
        grant.reset();
        nameGrant();
        find("#grant-errors").hidden = true;
        window.adminDialogs.open(find("#grant-dialog"));
    });
    window.adminApi.saveForm(grant, {
        button: find("#grant-submit"),
        errors: find("#grant-errors"),
        labels: { nickname: "닉네임", tokens: "토큰", reason: "사유" },
        send: () => {
            const count = tokens(grant.elements.tokens);
            return post("grants", {
                nickname: grant.elements.nickname.value.trim(),
                tokens: taking() ? -count : count,
                reason: grant.elements.reason.value
            });
        },
        done: result => `${result.nickname}: 토큰 ${number(Math.abs(result.tokens))}개를 ${result.tokens > 0 ? "주었습니다" : "뺐습니다"}. (남은 토큰 ${number(result.balance)}개)`
    });

    const assign = find("#assign-form");
    const order = assign.elements.orderId; // 기다리는 신청이 없으면 없음
    let deposit = null;
    let arrived = 0;
    for (const button of document.querySelectorAll(".assign-deposit")) {
        button.addEventListener("click", () => {
            assign.reset();
            deposit = button.dataset.id;
            arrived = Number(button.dataset.amount);
            find("#assign-said").textContent = button.dataset.said;
            find("#assign-errors").hidden = true;
            window.adminDialogs.open(find("#assign-dialog"));
        });
    }
    if (order) {
        // 들어온 돈만큼을 신청한 때의 값으로 셈해 적어 둠(고칠 수 있음).
        order.addEventListener("change", () => {
            const { tokens: count, amount } = order.selectedOptions[0].dataset;
            assign.elements.tokens.value = count ? Math.floor(arrived * Number(count) / Number(amount)) : "";
        });
        window.adminApi.saveForm(assign, {
            button: find("#assign-submit"),
            errors: find("#assign-errors"),
            labels: { orderId: "기다리는 신청", tokens: "넣을 토큰" },
            send: () => {
                if (!order.value) {
                    throw { status: 400, message: "기다리는 신청을 고르세요." };
                }
                return post(`deposits/${deposit}/assign`, { orderId: Number(order.value), tokens: tokens(assign.elements.tokens) });
            },
            done: result => `토큰 ${number(result.tokens)}개를 넣었습니다.`
        });
    }

    window.adminDialogs.confirmEach({
        buttons: ".confirm-order",
        dialog: find("#confirm-dialog"),
        name: find("#confirm-said"),
        nameKey: "said",
        opening: button => {
            find("#confirm-tokens").textContent = number(Number(button.dataset.tokens));
        },
        errors: find("#confirm-errors"),
        confirm: find("#confirm-submit"),
        action: id => post(`orders/${id}/confirm`),
        doneMessage: () => "토큰을 넣었습니다."
    });
    window.adminDialogs.confirmEach({
        buttons: ".drop-order",
        dialog: find("#drop-dialog"),
        name: find("#drop-said"),
        nameKey: "said",
        errors: find("#drop-errors"),
        confirm: find("#drop-submit"),
        action: id => post(`orders/${id}/drop`),
        doneMessage: () => "신청을 뺐습니다."
    });
    window.adminDialogs.confirmEach({
        buttons: ".end-top",
        dialog: find("#top-dialog"),
        name: find("#top-said"),
        nameKey: "said",
        opening: button => {
            find("#top-tokens").textContent = number(button.dataset.tokens);
        },
        errors: find("#top-errors"),
        confirm: find("#top-submit"),
        action: id => post(`tops/${id}/end`),
        doneMessage: () => "광고를 내렸습니다."
    });
    window.adminDialogs.confirmEach({
        buttons: ".dismiss-deposit",
        dialog: find("#dismiss-dialog"),
        name: find("#dismiss-said"),
        nameKey: "said",
        errors: find("#dismiss-errors"),
        confirm: find("#dismiss-submit"),
        action: id => post(`deposits/${id}/dismiss`),
        doneMessage: () => "목록에서 뺐습니다."
    });
})();
