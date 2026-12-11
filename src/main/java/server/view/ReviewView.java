package server.view;

import lombok.*;
import server.persistence.dao.ReviewDAO;
import server.persistence.dto.ReviewDTO;
import server.persistence.dto.SupportDTO;
import server.persistence.dto.UserDTO;
import server.service.FundingSupportService;
import server.service.ReviewService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Scanner;

@Getter
@Setter
@ToString
@Builder
@RequiredArgsConstructor
public class ReviewView {
    private final ReviewDAO reviewDAO;
    private final ReviewService reviewService;
    private final FundingSupportService fss;

    public void input(Scanner sc, UserDTO loginUser) {
        List<SupportDTO> supports = fss.findSupports(loginUser.getUserId());

        printSupports(supports);
        System.out.println("리뷰를 등록하시겠습니까?(y/n)");
        char cont = Character.toUpperCase(sc.next().charAt(0));

        if (cont != 'Y')
            return;

        if (!reviewService.isSupporter(loginUser))
            throw new IllegalStateException("해당 유저는 서포터가 아닙니다.");

        sc.nextLine(); // 버퍼 비우기

        System.out.print("리뷰를 등록할 프로젝트 ID: ");
        Long supportProjectId = sc.nextLong();
        sc.nextLine();

        System.out.print("리뷰 내용: ");
        String content = sc.nextLine();

        System.out.print("평점(0.0 ~ 5.0): ");
        BigDecimal score = sc.nextBigDecimal();
        sc.nextLine();

        ReviewDTO reviewDTO = ReviewDTO.builder()
                .content(content)
                .score(score)
                .build();

        Long reviewId = reviewService.append(
                reviewDTO,
                loginUser.getUserId(),
                supportProjectId
        );

        System.out.println("리뷰 등록 완료! 리뷰 ID: " + reviewId);
    }

    private void printSupports(List<SupportDTO> supports) {

        System.out.println("\n========== 나의 후원 내역 ==========");

        if (supports.isEmpty()) {
            System.out.println("후원 내역이 없습니다.");
            return;
        }

        for (int i = 0; i < supports.size(); i++) {
            SupportDTO support = supports.get(i);

            System.out.println("[" + (i + 1) + "번째 후원]");
            System.out.println("후원 번호: " + support.getSupportId());
            System.out.println("프로젝트: " + support.getProjectTitle());
            System.out.println("프로젝트 ID: " + support.getProjectId());
            System.out.println("리워드: " + support.getRewardTitle());
            System.out.println("리워드 ID: " + support.getRewardId());
            System.out.println("----------------------------------");
        }

        System.out.println("총 후원 건수: " + supports.size());
    }
}