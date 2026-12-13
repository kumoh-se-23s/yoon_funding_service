package client.view;

import global.protocol.dto.*;
import global.protocol.dto.item.FundingRewardItem;
import global.protocol.dto.item.FundingSummaryItem;
import global.protocol.dto.item.FundingSupporterItem;
import global.protocol.dto.item.ProjectListItem;

import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// 프로젝트 둘러보기(목록), 펀딩 현황 화면
public class ProjectListClientView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ConsoleInput in;

    public ProjectListClientView(ConsoleInput in) {
        this.in = in;
    }

    // 카테고리, 진행 상태, 정렬, 검색어 입력 -> 그냥 Enter 치면 전체/최신순
    public ProjectListRequest inputListRequest() {
        System.out.println("\n=== 프로젝트 둘러보기 ===");
        System.out.println("카테고리  1: 테크·가전  2: 패션·잡화  3: 뷰티  4: 푸드");
        System.out.println("          5: 홈·리빙  6: 취미·문구  7: 반려동물  8: 문화·레저");
        int category = optionalNumber("카테고리 번호 (Enter: 전체): ", 1, 8, -1);
        int status = optionalNumber("진행 상태 (1: 진행 중, 2: 마감, Enter: 전체): ", 1, 2, 0);
        System.out.println("정렬  1: 최신순  2: 모집금액순  3: 마감임박순  4: 좋아요순");
        int sort = optionalNumber("정렬 번호 (Enter: 최신순): ", 1, 4, 1);
        String keyword = in.line("제목 검색어 (Enter: 없음): ").strip();
        return new ProjectListRequest(category, status, sort, keyword);
    }

    public void printList(ProjectListResponse res) {
        System.out.println("\n[프로젝트 목록] " + res.items().size() + "개");
        if (res.items().isEmpty()) {
            System.out.println("조건에 맞는 프로젝트가 없습니다.");
            return;
        }
        TablePrinter t = new TablePrinter("ID", "제목", "카테고리", "상태", "목표 금액", "모인 금액", "달성률", "좋아요", "펀딩 기간")
                .alignRight(0, 4, 5, 6, 7);
        for (ProjectListItem p : res.items()) {
            t.addRow(p.projectId(), p.title(), p.category(),
                    p.progressStatus() + (p.soldOut() ? " (품절)" : ""),
                    won(p.goalAmount()), won(p.fundedAmount()), rate(p.fundedAmount(), p.goalAmount()),
                    p.likeCount(), date(p.fundingStartAt()) + " ~ " + date(p.fundingEndAt()));
        }
        t.print();
    }

    // 메이커 본인 프로젝트 펀딩 현황 (프로젝트 요약 -> 리워드별 -> 후원자/배송)
    public void printFundingStatus(FundingStatusResponse res) {
        System.out.println("\n=== 프로젝트별 펀딩 현황 ===");
        new TablePrinter("항목", "내용")
                .addRow("프로젝트", "[" + res.projectId() + "] " + res.title())
                .addRow("목표 금액", won(res.goalAmount()))
                .addRow("총 후원 금액", won(res.totalFundedAmount()) + " (" + rate(res.totalFundedAmount(), res.goalAmount()) + ")")
                .addRow("심사 상태", res.approvalStatus())
                .addRow("진행 상태", res.progressStatus())
                .addRow("펀딩 기간", date(res.fundingStartAt()) + " ~ " + date(res.fundingEndAt()))
                .addRow("배송 상태", res.deliveryStatus())
                .print();

        System.out.println("\n[리워드별 후원 현황]");
        if (res.rewards().isEmpty()) {
            System.out.println("등록한 리워드가 없습니다.");
        } else {
            TablePrinter t = new TablePrinter("ID", "리워드", "가격", "총 수량", "신청", "남은 수량", "후원 금액")
                    .alignRight(0, 2, 3, 4, 5, 6);
            for (FundingRewardItem r : res.rewards()) {
                t.addRow(r.rewardId(), r.title(), won(r.price()), r.totalCount(), r.appliedQuantity(),
                        r.remainingQuantity(), won(r.fundedAmount()));
            }
            t.print();
        }

        System.out.println("\n[후원 내역 및 배송 정보] 취소되지 않은 후원 " + res.supporters().size() + "건");
        if (res.supporters().isEmpty()) {
            System.out.println("후원 내역이 없습니다.");
            return;
        }
        TablePrinter t = new TablePrinter("후원ID", "후원자", "리워드", "수량", "후원 일시", "수령인", "연락처", "배송 주소")
                .alignRight(0, 3);
        for (FundingSupporterItem s : res.supporters()) {
            String address = s.deliveryAddress() == null ? "-" : s.deliveryAddress()
                    + (s.deliveryDetailAddress() == null || s.deliveryDetailAddress().isBlank() ? "" : " " + s.deliveryDetailAddress());
            t.addRow(s.supportId(), s.supporterName() + " (" + s.supporterNickname() + ")", s.rewardTitle(),
                    s.rewardCount(), date(s.processedAt()), s.recipientName(), s.recipientContact(), address);
        }
        t.print();
    }

    public AllFundingStatusRequest inputAllFundingSort() {
        System.out.println("\n=== 전체 펀딩 현황 ===");
        System.out.println("정렬  1: 최신순  2: 모금액 많은순  3: 모금액 적은순  4: 달성률 높은순");
        System.out.println("      5: 달성률 낮은순  6: 후원자 많은순  7: 후원자 적은순");
        return new AllFundingStatusRequest(optionalNumber("정렬 번호 (Enter: 최신순): ", 1, 7, 1));
    }

    public void printAllFundingStatus(AllFundingStatusResponse res) {
        System.out.println("\n[전체 펀딩 현황] " + res.items().size() + "개");
        if (res.items().isEmpty()) {
            System.out.println("프로젝트가 없습니다.");
            return;
        }
        TablePrinter t = new TablePrinter("ID", "제목", "목표 금액", "모금액", "달성률", "후원자 수").alignRight(0, 2, 3, 4, 5);
        for (FundingSummaryItem f : res.items()) {
            String rate = f.achievementRate() == null ? "-" : f.achievementRate().setScale(1, RoundingMode.HALF_UP) + "%";
            t.addRow(f.projectId(), f.title(), won(f.goalAmount()), won(f.fundedAmount()), rate, f.supporterCount() + "명");
        }
        t.print();
    }

    // Enter면 기본값, 범위 밖이면 다시 입력
    private int optionalNumber(String prompt, int min, int max, int defaultValue) {
        while (true) {
            String s = in.line(prompt).strip();
            if (s.isEmpty()) return defaultValue;
            try {
                int n = Integer.parseInt(s);
                if (n >= min && n <= max) return n;
            } catch (NumberFormatException ignored) {
            }
            System.out.println("  " + min + " ~ " + max + " 사이로 입력해 주세요.");
        }
    }

    private static String won(long v) {
        return String.format("%,d원", v);
    }

    private static String rate(long funded, long goal) {
        return goal <= 0 ? "-" : String.format("%.1f%%", funded * 100.0 / goal);
    }

    private static String date(LocalDateTime t) {
        return t == null ? "미정" : t.format(DATE);
    }
}
