package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 프로젝트 상세보기 (모든 유저 유형)
 * HandlingCode: PROJECT_DETAIL   방향: 클라이언트 -> 서버
 *
 * 이벤트 흐름: 프로젝트 목록 조회 -> 프로젝트 선택 -> 상세보기
 *             -> (응답의 availableActions 에 따라) 리워드 신청 / 좋아요 / 리뷰 보기 / 돌아가기
 *
 * 사용자 ID(토큰)는 보내지 않는다. 서버가 세션의 로그인 사용자 유형에 따라 보여 줄 내용을 정한다.
 *
 * 볼 수 있는 프로젝트
 *  - 서포터 / 다른 메이커 : 승인(approved)된 프로젝트
 *  - 프로젝트를 만든 메이커 : 본인 프로젝트 전부 (심사 대기·반려 포함)
 *  - 관리자               : 전부
 *
 * 실패 유형(ErrorCode): USER_NOT_FOUND (로그인 정보 없음), INVALID_INPUT (프로젝트 ID 누락),
 *                     PROJECT_NOT_FOUND, PROJECT_NOT_APPROVED (승인되지 않은 남의 프로젝트)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectDetailRequest {
    private long projectId;
}
