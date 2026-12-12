package client.view;

import java.util.Scanner;

public class ConsoleInput {

    private final Scanner sc;

    public ConsoleInput(Scanner sc) {
        this.sc = sc;
    }

    public String line(String prompt) {
        System.out.print(prompt);
        return sc.nextLine().trim();
    }

    public int number(String prompt) {
        while (true) {
            String s = line(prompt);
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                System.out.println("  숫자로 입력해 주세요.");
            }
        }
    }

    public int number(String prompt, int min, int max) {
        while (true) {
            int n = number(prompt);
            if (n >= min && n <= max) return n;
            System.out.println("  " + min + " ~ " + max + " 사이로 입력해 주세요.");
        }
    }

    public boolean yes(String prompt) {
        while (true) {
            String s = line(prompt + " (y/n): ");
            if (s.equalsIgnoreCase("y")) return true;
            if (s.equalsIgnoreCase("n")) return false;
            System.out.println("  y 또는 n 을 입력해 주세요.");
        }
    }
}
