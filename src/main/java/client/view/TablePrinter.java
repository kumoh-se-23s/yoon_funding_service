package client.view;

import org.jline.utils.WCWidth;

import java.util.ArrayList;
import java.util.List;

/**
 * CLI 화면에서 목록을 표(table) 형태로 출력하는 도구.
 * (후원 내역 조회, 프로젝트 상세보기의 리워드 목록, 리뷰 목록 등에서 사용)
 *
 * 한글은 콘솔에서 영문보다 두 칸을 차지하므로, 글자 수가 아니라 "화면 폭" 기준으로 칸을 맞춘다.
 * 문자별 화면 폭은 JLine 라이브러리(org.jline.utils.WCWidth)로 계산한다.
 * (시험해 본 Java 표 라이브러리들은 글자 수 기준이라 한글 줄이 어긋나서, 테두리 그리기는 여기서 한다)
 *
 * 사용 예)
 *   TablePrinter t = new TablePrinter("번호", "프로젝트", "금액");
 *   t.alignRight(2);                       // 금액 칸은 오른쪽 정렬
 *   t.addRow("1", "스마트 텀블러", "25,000");
 *   t.print();
 *
 *   +------+---------------+--------+
 *   | 번호 | 프로젝트      |   금액 |
 *   +------+---------------+--------+
 *   | 1    | 스마트 텀블러 | 25,000 |
 *   +------+---------------+--------+
 */
public class TablePrinter {

    /** 한 칸에 표시할 최대 화면 폭. 넘으면 "..." 으로 줄인다. */
    static final int MAX_CELL_WIDTH = 40;

    /** 출력할 행이 없을 때 표 안에 보여줄 문구 */
    private static final String EMPTY_MESSAGE = "(내역 없음)";

    private final String[] headers;
    private final boolean[] rightAlign;
    private final List<String[]> rows = new ArrayList<>();

    public TablePrinter(String... headers) {
        this.headers = headers;
        this.rightAlign = new boolean[headers.length];
    }

    /** 지정한 칸(0부터)을 오른쪽 정렬한다. 숫자/금액 칸에 사용. */
    public TablePrinter alignRight(int... columns) {
        for (int c : columns) {
            rightAlign[c] = true;
        }
        return this;
    }

    /** 한 줄 추가. 값이 null 이면 빈 칸, 칸 수가 모자라면 빈 칸으로 채운다. */
    public TablePrinter addRow(Object... values) {
        String[] row = new String[headers.length];
        for (int i = 0; i < headers.length; i++) {
            Object v = (i < values.length) ? values[i] : null;
            row[i] = cut(v == null ? "" : String.valueOf(v));
        }
        rows.add(row);
        return this;
    }

    public void print() {
        int[] widths = new int[headers.length];
        for (int i = 0; i < headers.length; i++) {
            widths[i] = displayWidth(headers[i]);
            for (String[] row : rows) {
                widths[i] = Math.max(widths[i], displayWidth(row[i]));
            }
        }

        // 내역이 없을 때 안내 문구가 표보다 넓으면 마지막 칸을 넓혀 테두리가 어긋나지 않게 한다
        if (rows.isEmpty()) {
            int inner = separator(widths).length() - 4;
            int need = displayWidth(EMPTY_MESSAGE) - inner;
            if (need > 0) widths[widths.length - 1] += need;
        }

        String line = separator(widths);
        System.out.println(line);
        System.out.println(formatRow(headers, widths, false));
        System.out.println(line);
        if (rows.isEmpty()) {
            System.out.println("| " + pad(EMPTY_MESSAGE, line.length() - 4, false) + " |");
        }
        for (String[] row : rows) {
            System.out.println(formatRow(row, widths, true));
        }
        System.out.println(line);
    }

    private String formatRow(String[] cells, int[] widths, boolean useAlign) {
        StringBuilder sb = new StringBuilder("|");
        for (int i = 0; i < cells.length; i++) {
            sb.append(' ').append(pad(cells[i], widths[i], useAlign && rightAlign[i])).append(" |");
        }
        return sb.toString();
    }

    private static String separator(int[] widths) {
        StringBuilder sb = new StringBuilder("+");
        for (int w : widths) {
            sb.append("-".repeat(w + 2)).append('+');
        }
        return sb.toString();
    }

    private static String pad(String s, int width, boolean right) {
        String space = " ".repeat(Math.max(0, width - displayWidth(s)));
        return right ? space + s : s + space;
    }

    /** 칸 폭이 MAX_CELL_WIDTH 를 넘으면 잘라서 "..." 을 붙인다. 줄바꿈은 공백으로 바꾼다. */
    private static String cut(String s) {
        s = s.replace('\n', ' ').replace('\r', ' ');
        if (displayWidth(s) <= MAX_CELL_WIDTH) {
            return s;
        }
        StringBuilder sb = new StringBuilder();
        int w = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            int cw = charWidth(cp);
            if (w + cw > MAX_CELL_WIDTH - 3) break;
            sb.appendCodePoint(cp);
            w += cw;
            i += Character.charCount(cp);
        }
        return sb.append("...").toString();
    }

    /** 문자열이 콘솔에서 차지하는 폭 (한글·한자·전각 문자는 2칸) */
    public static int displayWidth(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            w += charWidth(cp);
            i += Character.charCount(cp);
        }
        return w;
    }

    /**
     * 문자 하나의 화면 폭은 JLine 의 WCWidth(터미널 표준 wcwidth 구현)로 계산한다.
     * 한글·한자·전각 문자·이모지 = 2, 결합 문자 등 폭이 없는 문자 = 0.
     * 제어 문자는 -1 을 돌려주므로 0 으로 본다.
     */
    private static int charWidth(int cp) {
        return Math.max(0, WCWidth.wcwidth(cp));
    }
}
