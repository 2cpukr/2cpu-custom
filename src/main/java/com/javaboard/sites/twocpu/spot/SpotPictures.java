package com.javaboard.sites.twocpu.spot;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.banner.BannerImageStore;
import com.javaboard.service.common.LinkUrls;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/** 회원이 올린 광고 그림: 자리의 크기와 비율이 맞는 것만 배너 그림과 같은 곳에 둡니다. 쓰지 않게 된 것은 밤에 지워집니다({@link SpotBanners}). */
@Component
class SpotPictures {

    /** 비율이 이만큼 달라도 받습니다(크기를 반올림해 만든 그림). */
    private static final double SLACK = 0.02;

    private final BannerImageStore images;

    SpotPictures(BannerImageStore images) {
        this.images = images;
    }

    long maxBytes() {
        return images.maxBytes();
    }

    boolean exists(String imageFile) {
        return images.exists(imageFile);
    }

    /** @param field 잘못을 알릴 칸 */
    String store(Spot spot, MultipartFile file, String field) {
        String name;
        try {
            name = images.upload(file).imageFile();
        } catch (BusinessException e) {
            throw new BusinessException(e.getStatus(), field, e.getMessage());
        }
        if (images.sizeOf(name).filter(size -> fits(spot, size.width, size.height)).isEmpty()) {
            images.delete(name);
            throw new BusinessException(HttpStatus.BAD_REQUEST, field, "그림 크기를 " + sizes(spot) + "로 맞춰 주세요.");
        }
        return name;
    }

    private static boolean fits(Spot spot, int width, int height) {
        double wanted = (double) spot.getWidth() / spot.getHeight();
        return width >= spot.getWidth() && Math.abs((double) width / height - wanted) <= wanted * SLACK;
    }

    static String sizes(Spot spot) {
        return "%d×%dpx(선명하게는 %d×%dpx)".formatted(spot.getWidth(), spot.getHeight(), spot.getWidth() * 2, spot.getHeight() * 2);
    }

    static String link(String link, String field) {
        try {
            return LinkUrls.checked(link);
        } catch (BusinessException e) {
            throw new BusinessException(e.getStatus(), field, e.getMessage());
        }
    }
}
