package client.view;

import global.protocol.dto.*;
import global.protocol.dto.item.MakerProjectItem;
import global.protocol.dto.item.MakerRewardItem;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;

/** 메이커와 심사 담당자의 입력·출력. 인증 정보는 요청 DTO에 담지 않는다. */
public final class ProjectManagementClientView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
            .withResolverStyle(ResolverStyle.STRICT);

    @FunctionalInterface
    public interface ImageReader {
        byte[] read(Path path) throws IOException;
    }

    private final ConsoleInput input;
    private final ImageReader images;

    public ProjectManagementClientView(ConsoleInput input, ImageReader images) {
        this.input = input;
        this.images = images;
    }

    public String makerMenu() {
        System.out.println("""
                [메이커]
                1. 프로젝트 등록(+대표 이미지)   2. 리워드 등록   3. 프로젝트 심사 신청
                4. 내 프로젝트 조회            5. 리워드 조회   6. 심사 결과 조회
                7. 프로젝트 수정              8. 리워드 수정   9. 리워드 삭제
                10. 이미지 교체              11. 승인 후 일정 등록  12. 이미지 다운로드 검증
                0. 로그아웃
                """);
        return line("선택");
    }

    public String adminMenu() {
        System.out.println("[관리자] 1. 심사 대기 목록  2. 승인  3. 거절  0. 로그아웃");
        return line("선택");
    }

    public String line(String label) {
        return input.line(label + " > ");
    }

    public long id(String label) {
        return Long.parseLong(line(label));
    }

    public long projectId() {
        return id("프로젝트 ID");
    }

    public RegisterProjectRequest registerProject() throws IOException {
        return new RegisterProjectRequest(projectForm(null), images.read(Path.of(line("대표 이미지 파일 경로"))));
    }

    public ReplaceThumbnailRequest replaceThumbnail() throws IOException {
        return new ReplaceThumbnailRequest(projectId(), images.read(Path.of(line("새 이미지 경로"))));
    }

    public RegisterScheduleRequest registerSchedule() {
        return new RegisterScheduleRequest(projectId(), date("예정 결제일", null), date("배송 시작일", null));
    }

    // 변경하지 않는 값도 요청에 포함한다. 기존 시각의 초 단위와 선택 항목의 null도 유지한다.
    public ProjectForm projectForm(MakerProjectItem old) {
        if (old != null) System.out.println("그대로 둘 항목은 Enter를 누르세요.");
        String title = text("프로젝트 제목", old == null ? null : old.title());
        String subtitle = text("부제목", old == null ? null : old.subtitle());
        String intro = text("소개", old == null ? null : old.introduction());
        String info = text("선물/상품 정보", old == null ? null : old.itemInfo());
        long goal = number("목표 금액", old == null ? null : old.goalAmount());
        String category = text("카테고리 (tech, fashion, beauty, food, living, hobby, pet, culture)",
                old == null ? null : old.category());
        LocalDateTime start = date("펀딩 시작일", old == null ? null : old.fundingStartAt());
        LocalDateTime end = date("펀딩 종료일", old == null ? null : old.fundingEndAt());
        return new ProjectForm(title, subtitle, intro, info, category, goal, start, end);
    }

    public RewardForm rewardForm(MakerRewardItem old) throws IOException {
        if (old != null) System.out.println("그대로 둘 항목은 Enter를 누르세요.");
        String title = text("리워드 이름", old == null ? null : old.title());
        String content = text("리워드 설명", old == null ? null : old.content());
        int count = Math.toIntExact(number("제공 수량", old == null ? null : old.totalCount()));
        long price = number("가격", old == null ? null : old.price());
        String path = line("리워드 이미지 파일 경로" + (old == null ? "" : " (빈칸이면 기존 이미지)"));
        byte[] image = path.isEmpty() && old != null ? old.imgBlob() : images.read(Path.of(path));
        return new RewardForm(title, content, image, count, price);
    }

    public void showProjects(FindByMakerResponse response) {
        if (response.items().isEmpty()) System.out.println("등록한 프로젝트가 없습니다.");
        response.items().forEach(p -> System.out.printf("#%d %s | 심사 %s | 진행 %s%n",
                p.projectId(), p.title(), p.approvalStatus(), p.progressStatus()));
    }

    public void showRewards(ListRewardsResponse response) {
        if (response.items().isEmpty()) System.out.println("등록한 리워드가 없습니다.");
        response.items().forEach(r -> System.out.printf("#%d %s | %,d원 | 수량 %d%n",
                r.rewardId(), r.title(), r.price(), r.totalCount()));
    }

    public void showReview(FindLatestReviewResponse response) {
        var review = response.review();
        if (review == null) {
            System.out.println("아직 심사를 신청하지 않았습니다.");
            return;
        }
        System.out.println("심사 상태 " + review.projectStatus());
        if (review.rejectReason() != null) System.out.println("거절 사유 " + review.rejectReason());
    }

    public void showPending(PendingProjectsResponse response) {
        if (response.items().isEmpty()) System.out.println("심사 대기 중인 프로젝트가 없습니다.");
        response.items().forEach(p -> System.out.printf("프로젝트 #%d | %s | 메이커 #%d | 신청일 %s%n",
                p.projectId(), p.title(), p.makerId(), p.submittedAt()));
    }

    private String text(String label, String previous) {
        String entered = line(label + (previous == null ? "" : " [현재 " + previous + "]"));
        return entered.isEmpty() ? previous : entered;
    }

    private long number(String label, Number previous) {
        String entered = line(label + (previous == null ? "" : " [현재 " + previous + "]"));
        return entered.isEmpty() && previous != null ? previous.longValue() : Long.parseLong(entered);
    }

    private LocalDateTime date(String label, LocalDateTime previous) {
        String entered = line(label + " (yyyy-MM-dd HH:mm)"
                + (previous == null ? "" : " [현재 " + previous.format(DATE) + "]"));
        return entered.isEmpty() && previous != null ? previous : LocalDateTime.parse(entered, DATE);
    }
}
