"use strict";

// 광고센터의 "광고 사기"(templates/spots/sale.html): 고른 자리의 수와 1주 합계.
(() => {
    const form = document.getElementById("spot-pick");
    if (!form) {
        return;
    }
    const picked = document.getElementById("spot-picked");
    const sum = document.getElementById("spot-sum");
    const show = () => {
        const chosen = [...form.querySelectorAll("input[name=spot]:checked")];
        const won = chosen.reduce((total, box) => total + Number(box.dataset.won), 0);
        picked.hidden = sum.hidden = chosen.length === 0;
        picked.textContent = `${chosen.length}개 고름`;
        sum.textContent = `1주 ${won.toLocaleString("ko-KR")}원`;
    };
    form.addEventListener("change", show);
    // 뒤로 왔을 때 브라우저가 되살린 체크도 셉니다.
    window.addEventListener("pageshow", show);
    form.addEventListener("submit", event => {
        if (!form.querySelector("input[name=spot]:checked")) {
            event.preventDefault();
            window.javaboardToast("자리를 고르세요.", event.submitter || form);
        }
    });
})();
