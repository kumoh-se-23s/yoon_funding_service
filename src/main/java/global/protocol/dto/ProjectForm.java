package global.protocol.dto;

import java.time.LocalDateTime;

/** 프로젝트 등록과 수정에 공통으로 쓰는 기본 정보. 작성자와 상태는 서버에서 관리한다. */
public record ProjectForm(
        String title, String subtitle, String introduction, String itemInfo,
        String category, Long goalAmount, LocalDateTime fundingStartAt, LocalDateTime fundingEndAt) { }
