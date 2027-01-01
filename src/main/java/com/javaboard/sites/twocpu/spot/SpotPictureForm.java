package com.javaboard.sites.twocpu.spot;

import com.javaboard.dto.common.PlainText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

/** 광고의 그림과 설명, 링크. 새 그림을 올리지 않으면 지금 것을 그대로 씁니다. */
public class SpotPictureForm {

    private MultipartFile file;

    @PlainText(message = "그림 설명에 줄바꿈이나 제어 문자는 넣을 수 없습니다.")
    @NotBlank(message = "그림 설명을 입력하세요.")
    @Size(max = SpotItem.ALT, message = "그림 설명은 " + SpotItem.ALT + "자까지 쓸 수 있습니다.")
    private String imageAlt;

    /** {@code https://}를 빼고 적으면 붙이므로 그만큼 짧게 받습니다. */
    @PlainText(message = "링크에 줄바꿈이나 제어 문자는 넣을 수 없습니다.")
    @NotBlank(message = "링크를 입력하세요.")
    @Size(max = SpotItem.LINK - 10, message = "링크가 너무 깁니다.")
    private String linkUrl;

    public MultipartFile getFile() { return file; }
    public void setFile(MultipartFile file) { this.file = file; }
    public String getImageAlt() { return imageAlt; }
    public void setImageAlt(String imageAlt) { this.imageAlt = SpotOrderForm.stripped(imageAlt); }
    public String getLinkUrl() { return linkUrl; }
    public void setLinkUrl(String linkUrl) { this.linkUrl = SpotOrderForm.stripped(linkUrl); }

    boolean uploads() {
        return file != null && !file.isEmpty();
    }
}
