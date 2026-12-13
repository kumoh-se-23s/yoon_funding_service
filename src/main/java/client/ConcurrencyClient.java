package client;

import client.network.ServerConnection;
import client.view.ConsoleInput;
import client.view.TablePrinter;
import global.network.Protocol;
import global.network.Response;
import global.protocol.HandlingCode;
import global.protocol.dto.*;
import global.protocol.dto.item.RewardItem;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.*;

/**
 * 리워드 신청 동시성 제어 시연 (통신 버전).
 *
 * 서포터 여러 명이 각자 서버에 접속(연결 = 서버 스레드 하나)해서 로그인한 뒤,
 * 같은 리워드를 "동시에" 신청한다. 서버는 리워드 행 잠금(SELECT ... FOR UPDATE)으로 남은 수량보다 많이 팔리지 않게 한다.
 *
 * 실행 : ConcurrencyClient [서버IP] [포트]
 */
public class ConcurrencyClient {

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : Protocol.DEFAULT_PORT;
        ConsoleInput in = new ConsoleInput(new Scanner(System.in));

        System.out.println("===== 리워드 신청 동시성 제어 (서버 " + host + ":" + port + ") =====");
        System.out.println("* 예) 프로젝트 4, 리워드 7, 수량 1, 서포터 user03,user09,user10,user11,user12,user13 / 비밀번호 User1234!");
        long projectId = in.number("프로젝트 ID: ");
        long rewardId = in.number("리워드 ID: ");
        int count = in.number("1명당 신청 수량: ", 1, 100);
        String line = in.line("동시에 신청할 서포터 아이디 (쉼표로 구분): ");
        String password = in.line("서포터들의 비밀번호 (모두 같다고 가정): ");

        // 1) 서포터마다 연결 하나씩 만들고 로그인
        List<ServerConnection> conns = new ArrayList<>();
        List<String> names = new ArrayList<>();
        try {
            for (String token : line.split(",")) {
                String loginId = token.trim();
                if (loginId.isEmpty()) continue;
                ServerConnection c = new ServerConnection(host, port);
                Response<LoginResponse> r = c.request(HandlingCode.LOGIN, new LoginRequest(loginId, password), LoginResponse.class);
                if (!r.isSuccess()) {
                    System.out.println("  " + loginId + " 로그인 실패 → 제외 (" + r.getErrorCode().getMessage() + ")");
                    c.close();
                    continue;
                }
                conns.add(c);
                names.add(loginId);
            }
            if (conns.isEmpty()) {
                System.out.println("신청할 서포터가 없습니다.");
                return;
            }
            System.out.println(conns.size() + "명 접속 + 로그인 완료 (서버에서는 연결마다 스레드 하나)");
            printStock("신청 전", conns.get(0), projectId, rewardId);

            // 2) 모든 스레드를 준비시킨 뒤 한꺼번에 출발
            ExecutorService pool = Executors.newFixedThreadPool(conns.size());
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Response<SupportRewardResponse>>> futures = new ArrayList<>();
            for (ServerConnection c : conns) {
                SupportRewardRequest req = SupportRewardRequest.builder()
                        .projectId(projectId).rewardId(rewardId).rewardCount(count).build();
                futures.add(pool.submit(() -> {
                    start.await();
                    return c.request(HandlingCode.SUPPORT_REWARD, req, SupportRewardResponse.class);
                }));
            }
            start.countDown();

            TablePrinter table = new TablePrinter("서포터", "결과", "후원ID", "신청 후 남은 수량 / 실패 사유").alignRight(2);
            List<long[]> succeeded = new ArrayList<>();   // {연결 순번, 후원ID}
            for (int i = 0; i < conns.size(); i++) {
                try {
                    Response<SupportRewardResponse> r = futures.get(i).get();
                    if (r.isSuccess()) {
                        succeeded.add(new long[]{i, r.getBody().getSupportId()});
                        table.addRow(names.get(i), "성공", r.getBody().getSupportId(), r.getBody().getRemainQty() + "개");
                    } else {
                        table.addRow(names.get(i), "실패", "-", r.getErrorCode().getMessage());
                    }
                } catch (ExecutionException e) {
                    table.addRow(names.get(i), "오류", "-", e.getCause().toString());
                }
            }
            pool.shutdown();

            System.out.println("\n[동시 신청 결과] 성공 " + succeeded.size() + "명 / 실패 " + (conns.size() - succeeded.size()) + "명");
            table.print();
            printStock("신청 후", conns.get(0), projectId, rewardId);

            // 3) 시연 후 되돌리기
            if (!succeeded.isEmpty() && in.yes("테스트로 신청한 후원 " + succeeded.size() + "건을 취소해서 수량을 되돌릴까요?")) {
                for (long[] s : succeeded) {
                    Response<CancelSupportResponse> r = conns.get((int) s[0]).request(HandlingCode.CANCEL_SUPPORT,
                            new CancelSupportRequest(s[1]), CancelSupportResponse.class);
                    System.out.println("  후원 " + s[1] + " 취소: " + (r.isSuccess() ? "완료" : r.getErrorCode().getMessage()));
                }
                printStock("되돌린 후", conns.get(0), projectId, rewardId);
            }
        } finally {
            // 4) 로그아웃 후 연결 정상 종료
            for (ServerConnection c : conns) {
                try {
                    c.request(HandlingCode.LOGOUT, new LogoutRequest(), ResultDTO.class);
                } catch (IOException ignored) {
                }
                c.close();
            }
        }
    }

    /** 상세보기 요청으로 리워드의 신청/총수량을 읽어 한 줄로 보여 준다 */
    private static void printStock(String label, ServerConnection c, long projectId, long rewardId) throws IOException {
        Response<ProjectDetailResponse> r = c.request(HandlingCode.PROJECT_DETAIL,
                new ProjectDetailRequest(projectId), ProjectDetailResponse.class);
        if (!r.isSuccess()) {
            System.out.println("[" + label + "] 리워드 수량 조회 실패: " + r.getErrorCode().getMessage());
            return;
        }
        RewardItem reward = r.getBody().getRewards().stream()
                .filter(x -> x.getRewardId() == rewardId).findFirst().orElse(null);
        if (reward == null) {
            System.out.println("[" + label + "] 프로젝트 " + projectId + " 에 리워드 " + rewardId + " 이(가) 없습니다.");
            return;
        }
        System.out.println("[" + label + "] 리워드 " + rewardId + " '" + reward.getRewardName() + "': 신청 "
                + reward.getAppliedCount() + "/" + reward.getTotalCount() + ", 남은 수량 " + reward.getRemainCount()
                + (reward.isSoldOut() ? " (소진)" : ""));
    }
}
