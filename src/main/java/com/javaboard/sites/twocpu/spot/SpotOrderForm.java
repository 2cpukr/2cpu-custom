package com.javaboard.sites.twocpu.spot;

import com.javaboard.dto.common.PlainText;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 광고 신청: 광고 여러 개와 입금자 이름, 세금계산서를 받을 곳. 화면의 스크립트(site-ui/twocpu-spots.js)가 보냅니다. */
public class SpotOrderForm {

    static final int MOST = 10;

    @Valid
    @NotEmpty(message = "광고를 하나 이상 넣으세요.")
    @Size(max = MOST, message = "한 번에 " + MOST + "개까지 신청할 수 있습니다.")
    private List<Item> items = new ArrayList<>();

    @PlainText(message = "입금자 이름에 줄바꿈이나 제어 문자는 넣을 수 없습니다.")
    @NotBlank(message = "입금자 이름을 입력하세요.")
    @Size(max = SpotOrder.DEPOSITOR, message = "입금자 이름은 " + SpotOrder.DEPOSITOR + "자까지 쓸 수 있습니다.")
    private String depositor;

    /** 화면에 보인 합계. 그 사이 값이 바뀌었으면 받지 않습니다. */
    @NotNull(message = "화면을 새로 고쳐 주세요.")
    private Integer total;

    private boolean tax;
    private String businessNo;

    @Size(max = 120, message = "이메일은 120자까지 쓸 수 있습니다.")
    @Email(message = "이메일을 name@example.com처럼 적어 주세요.")
    private String taxEmail;

    @AssertTrue(message = "사업자등록번호 숫자 10자리를 적어 주세요.")
    public boolean isBusinessNoGiven() {
        return !tax || businessNo != null && businessNo.length() == 10;
    }

    @AssertTrue(message = "받을 이메일을 입력하세요.")
    public boolean isTaxEmailGiven() {
        return !tax || taxEmail != null && !taxEmail.isBlank();
    }

    /** 광고 하나. {@code again}은 그림을 그대로 쓸 내 광고이고, 새 그림을 올리면 그것이 먼저입니다. */
    public static class Item extends SpotPictureForm {

        @NotNull(message = "자리를 고르세요.")
        private Long spotId;

        @NotNull(message = "시작하는 날을 고르세요.")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate startsOn;

        @NotNull(message = "기간을 고르세요.")
        private Integer weeks;

        private Long again;

        public Long getSpotId() { return spotId; }
        public void setSpotId(Long spotId) { this.spotId = spotId; }
        public LocalDate getStartsOn() { return startsOn; }
        public void setStartsOn(LocalDate startsOn) { this.startsOn = startsOn; }
        public Integer getWeeks() { return weeks; }
        public void setWeeks(Integer weeks) { this.weeks = weeks; }
        public Long getAgain() { return again; }
        public void setAgain(Long again) { this.again = again; }
    }

    static String stripped(String value) {
        return value == null ? null : value.strip();
    }

    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }
    public String getDepositor() { return depositor; }
    public void setDepositor(String depositor) { this.depositor = stripped(depositor); }
    public Integer getTotal() { return total; }
    public void setTotal(Integer total) { this.total = total; }
    public boolean isTax() { return tax; }
    public void setTax(boolean tax) { this.tax = tax; }
    public String getBusinessNo() { return businessNo; }
    public void setBusinessNo(String businessNo) { this.businessNo = businessNo == null ? null : businessNo.replaceAll("[\\s-]", "").replaceAll(".*\\D.*", ""); }
    public String getTaxEmail() { return taxEmail; }
    public void setTaxEmail(String taxEmail) { this.taxEmail = stripped(taxEmail); }
}
