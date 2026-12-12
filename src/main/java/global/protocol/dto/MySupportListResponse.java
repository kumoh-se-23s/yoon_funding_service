package global.protocol.dto;

import java.util.ArrayList;
import java.util.List;

import global.protocol.dto.item.SupportItem;
import global.protocol.type.SupportListFilter;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 후원 내역 조회 성공
 * HandlingCode: MY_SUPPORT_LIST   SuccessCode: MY_SUPPORT_LIST_OK   방향: 서버 -> 클라이언트
 *
 * 내역이 없으면 items 는 빈 목록이다 (실패가 아니다). 정렬은 신청일 최신순.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MySupportListResponse {
    // 요청에 적용된 필터
    private SupportListFilter filter = SupportListFilter.ALL;

    // 후원 내역 (SupportItem 목록)
    private List<SupportItem> items = new ArrayList<>();

    // 후원 금액 합계 (목록에 있는 후원의 amount 합)
    private long totalAmount;
}
