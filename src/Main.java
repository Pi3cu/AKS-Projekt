import java.util.Scanner;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            char again;

            do {
                Dzielenie.runSimulator(scanner);

                System.out.print("\nCzy chcesz wykonać kolejne dzielenie? (t/n): ");
                String input = scanner.nextLine().trim().toLowerCase();
                again = input.length() > 0 ? input.charAt(0) : 'n';

                if (again == 't') {
                    System.out.println("\n\n");
                }

            } while (again == 't');

            System.out.println("\n╔══════════════════════════════════════════════════════════════╗");
            System.out.println("║  Koniec programu. Dziękujemy za użycie symulatora!          ║");
            System.out.println("╚══════════════════════════════════════════════════════════════╝");
        }
    }
}