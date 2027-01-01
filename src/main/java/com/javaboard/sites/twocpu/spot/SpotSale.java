package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.banner.BannerImageStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/** "광고 사기"와 신청 화면에 보이는 것. 노출과 클릭 수는 여기에서 알리지 않습니다(사용자 결정 2027-01-01). */
@Service
public class SpotSale {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");

    private final SpotPlaces places;
    private final SpotSeats seats;
    private final SpotItemRepository items;
    private final SpotPictures pictures;

    SpotSale(SpotPlaces places, SpotSeats seats, SpotItemRepository items, SpotPictures pictures) {
        this.places = places;
        this.seats = seats;
        this.items = items;
        this.pictures = pictures;
    }

    /** @param from 처음으로 1주가 비는 날("01-12부터"). 바로 되면 {@code null}이고, 석 달 안에 없으면 {@code full} */
    public record Offer(Long id, String name, String where, String size, int won, String map, String from, boolean full) {
    }

    /** 신청 화면의 자리 하나. {@code full}은 자리가 찬 날들(쉼표로). */
    public record Choice(Long id, String name, int won, int width, int height, String sizes, String full) {
    }

    /** 신청 화면을 열 때 이미 들어 있는 광고 하나. */
    public record Start(Long spotId, LocalDate first, Long again, String imageUrl, String imageAlt, String linkUrl) {
    }

    public record Form(List<Choice> choices, List<Start> starts, LocalDate first, LocalDate last, int most, long maxBytes) {
    }

    @Transactional(readOnly = true)
    public List<Offer> offers() {
        var selling = places.selling();
        var taken = seats.taken(selling.stream().map(SpotPlaces.Place::spot).toList());
        var first = seats.today().plusDays(SpotSeats.FIRST);
        return selling.stream().map(place -> {
            var spot = place.spot();
            var free = taken.firstFree(spot, first, 1);
            return new Offer(spot.getId(), spot.getName(), place.where(), size(spot), spot.getWeekWon(), place.slot().name(),
                    free.filter(day -> !day.equals(first)).map(day -> DAY.format(day) + "부터").orElse(null), free.isEmpty());
        }).toList();
    }

    /** 한 자리에 번갈아 나오는 광고 수. 자리마다 다르면 가장 많은 것. */
    @Transactional(readOnly = true)
    public int seats() {
        return places.selling().stream().mapToInt(place -> place.spot().getSeats()).max().orElse(0);
    }

    public long maxBytes() {
        return pictures.maxBytes();
    }

    static String size(Spot spot) {
        return spot.getWidth() + "×" + spot.getHeight() + "px";
    }

    /** @param asked 고른 자리들, {@code again}은 이어서 낼 내 광고(없으면 {@code null}) */
    @Transactional(readOnly = true)
    public Form form(Long memberId, List<Long> asked, Long again) {
        var spots = places.selling().stream().map(SpotPlaces.Place::spot).toList();
        var taken = seats.taken(spots);
        var choices = spots.stream().map(spot -> new Choice(spot.getId(), spot.getName(), spot.getWeekWon(), spot.getWidth(),
                spot.getHeight(), SpotPictures.sizes(spot),
                taken.fullDays(spot).stream().map(LocalDate::toString).collect(Collectors.joining(",")))).toList();
        var today = seats.today();
        var first = today.plusDays(SpotSeats.FIRST);
        var before = again == null ? null : items.findOwn(again, memberId)
                .filter(item -> item.getBannerId() != null && choices.stream().anyMatch(choice -> choice.id().equals(item.getSpotId())))
                .orElse(null);
        List<Start> starts;
        if (before != null) {
            var tomorrow = today.plusDays(SpotSeats.FIRST_AGAIN);
            var next = before.getEndsOn().plusDays(1);
            boolean kept = pictures.exists(before.getImageFile());
            starts = List.of(new Start(before.getSpotId(), next.isBefore(tomorrow) ? tomorrow : next, before.getId(),
                    kept ? BannerImageStore.url(before.getImageFile()) : null, before.getImageAlt(), before.getLinkUrl()));
        } else {
            starts = choices.stream().map(Choice::id).filter(asked::contains).limit(SpotOrderForm.MOST)
                    .map(id -> new Start(id, first, null, null, null, null)).toList();
        }
        if (starts.isEmpty() && !choices.isEmpty()) {
            starts = List.of(new Start(choices.getFirst().id(), first, null, null, null, null));
        }
        return new Form(choices, starts, first, today.plusDays(SpotSeats.LAST), SpotOrderForm.MOST, pictures.maxBytes());
    }
}
