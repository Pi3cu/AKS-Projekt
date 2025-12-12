import java.util.Scanner;

public class Dzielenie {
    // Stałe dla formatu IEEE 754 Double (64-bit)
    private static final int EXPONENT_BITS = 11;
    private static final int MANTISSA_BITS = 52;
    private static final int BIAS = 1023;

    // Maski bitowe
    private static final long SIGN_MASK = 0x8000000000000000L;
    private static final long EXPONENT_MASK = 0x7FF0000000000000L;
    private static final long MANTISSA_MASK = 0x000FFFFFFFFFFFFFL;

    /**
     * Klasa reprezentująca liczbę zmiennoprzecinkową w formacie IEEE 754
     */
    static class IEEE754Double {
        long sign;           // 0 lub 1
        long exponent;       // 11 bitów (0-2047)
        long mantissa;       // 52 bity
        double value;        // rzeczywista wartość

        IEEE754Double(double val) {
            this.value = val;
            long bits = Double.doubleToRawLongBits(val);

            this.sign = (bits & SIGN_MASK) >>> 63;
            this.exponent = (bits & EXPONENT_MASK) >>> 52;
            this.mantissa = bits & MANTISSA_MASK;
        }

        IEEE754Double(long sign, long exponent, long mantissa) {
            this.sign = sign;
            this.exponent = exponent;
            this.mantissa = mantissa;

            long bits = (sign << 63) | (exponent << 52) | mantissa;
            this.value = Double.longBitsToDouble(bits);
        }

        boolean isZero() {
            return exponent == 0 && mantissa == 0;
        }

        boolean isInfinity() {
            return exponent == 0x7FF && mantissa == 0;
        }

        boolean isNaN() {
            return exponent == 0x7FF && mantissa != 0;
        }

        boolean isDenormalized() {
            return exponent == 0 && mantissa != 0;
        }

        String toBinaryString() {
            StringBuilder sb = new StringBuilder();
            sb.append(sign);
            sb.append(" ");
            sb.append(String.format("%" + EXPONENT_BITS + "s", Long.toBinaryString(exponent)).replace(' ', '0'));
            sb.append(" ");
            sb.append(String.format("%" + MANTISSA_BITS + "s", Long.toBinaryString(mantissa)).replace(' ', '0'));
            return sb.toString();
        }
    }

    /**
     * Wykonuje dzielenie dwóch liczb zmiennoprzecinkowych IEEE 754
     */
    public static IEEE754Double divide(IEEE754Double dividend, IEEE754Double divisor) {

        // --- Obsługa przypadków specjalnych ---

        // NaN ÷ cokolwiek = NaN
        if (dividend.isNaN() || divisor.isNaN()) {
            return new IEEE754Double(Double.NaN);
        }

        // cokolwiek ÷ 0 = ±Infinity (z wyjątkiem 0÷0 i Inf÷0)
        if (divisor.isZero()) {
            if (dividend.isZero()) {
                return new IEEE754Double(Double.NaN); // 0 ÷ 0 = NaN
            }
            if (dividend.isInfinity()) {
                return new IEEE754Double(Double.NaN); // Inf ÷ 0 = NaN
            }
            long resultSign = dividend.sign ^ divisor.sign;
            return new IEEE754Double(resultSign == 0 ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY);
        }

        // 0 ÷ cokolwiek = ±0
        if (dividend.isZero()) {
            long resultSign = dividend.sign ^ divisor.sign;
            return new IEEE754Double(resultSign == 0 ? 0.0 : -0.0);
        }

        // Infinity ÷ Infinity = NaN
        if (dividend.isInfinity() && divisor.isInfinity()) {
            return new IEEE754Double(Double.NaN);
        }

        // Infinity ÷ liczba = ±Infinity
        if (dividend.isInfinity()) {
            long resultSign = dividend.sign ^ divisor.sign;
            return new IEEE754Double(resultSign == 0 ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY);
        }

        // liczba ÷ Infinity = ±0
        if (divisor.isInfinity()) {
            long resultSign = dividend.sign ^ divisor.sign;
            return new IEEE754Double(resultSign == 0 ? 0.0 : -0.0);
        }

        // --- Normalne dzielenie ---

        // 1. Oblicz znak wyniku (XOR znaków)
        long resultSign = dividend.sign ^ divisor.sign;

        // 2. Oblicz wykładnik wyniku (przed normalizacją)
        long exp1 = dividend.isDenormalized() ? 1 : dividend.exponent;
        long exp2 = divisor.isDenormalized() ? 1 : divisor.exponent;
        long resultExponent = exp1 - exp2 + BIAS;

        // 3. Przygotuj mantysy (dodaj ukryty bit dla liczb znormalizowanych)
        long mantissa1 = dividend.mantissa;
        long mantissa2 = divisor.mantissa;

        if (!dividend.isDenormalized()) {
            mantissa1 |= (1L << MANTISSA_BITS); // dodaj ukryty bit
        }
        if (!divisor.isDenormalized()) {
            mantissa2 |= (1L << MANTISSA_BITS); // dodaj ukryty bit
        }

        // 4. Wykonaj dzielenie mantys
        // Algorytm: aby podzielić dwie 53-bitowe liczby (z ukrytym bitem),
        // traktujemy je jako liczby [1.0, 2.0) i dzielimy
        long quotient = 0;
        long remainder = mantissa1;

        // Wykonujemy dzielenie bit po bicie
        // Potrzebujemy 53 bitów wyniku (52 mantysy + 1 ukryty bit)
        for (int i = 0; i < 53; i++) {
            quotient <<= 1;

            // Porównaj remainder z divisorem (dzielnikiem)
            // Jeśli remainder >= mantissa2, możemy odjąć
            if (Long.compareUnsigned(remainder, mantissa2) >= 0) {
                remainder -= mantissa2;
                quotient |= 1;
            }

            // Przesuń remainder w lewo dla następnej iteracji
            remainder <<= 1;
        }

        long resultMantissa = quotient;

        // 5. Normalizacja wyniku
        // Po dzieleniu, wynik może wymagać normalizacji
        // Sprawdzamy pozycję najbardziej znaczącego bitu

        if (resultMantissa == 0) {
            // Wynik to zero
            return new IEEE754Double(resultSign == 0 ? 0.0 : -0.0);
        }

        // Znajdź pozycję MSB
        int leadingZeros = Long.numberOfLeadingZeros(resultMantissa);
        int msbPosition = 63 - leadingZeros;

        // Chcemy aby MSB był na pozycji 52
        if (msbPosition > 52) {
            // Przesuwamy w prawo
            int shift = msbPosition - 52;
            resultMantissa >>>= shift;
            resultExponent += shift;
        } else if (msbPosition < 52) {
            // Przesuwamy w lewo
            int shift = 52 - msbPosition;
            resultMantissa <<= shift;
            resultExponent -= shift;
        }

        // Usuń ukryty bit (bit 52)
        resultMantissa &= MANTISSA_MASK;

        // 6. Sprawdź przepełnienie/niedopełnienie wykładnika
        if (resultExponent >= 0x7FF) {
            // Przepełnienie - zwróć Infinity
            return new IEEE754Double(resultSign == 0 ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY);
        }

        if (resultExponent <= 0) {
            // Niedopełnienie - zwróć 0
            return new IEEE754Double(resultSign == 0 ? 0.0 : -0.0);
        }

        return new IEEE754Double(resultSign, resultExponent, resultMantissa);
    }

    /**
     * Dzieli dwie mantysy używając algorytmu dzielenia binarnego
     * Obie mantysy mają już dodany ukryty bit (są 53-bitowe)
     */
    private static long divideMantissas(long dividend, long divisor) {
        // Aby uzyskać wynik z odpowiednią precyzją, wykonujemy dzielenie
        // które generuje wynik z bitem na pozycji 52 lub 53

        // Przesuwamy dzielną w lewo o 1 bit dla większej precyzji
        // To daje nam "headroom" dla dzielenia
        long shiftedDividend = dividend << 1;

        long quotient = 0;

        // Wykonujemy 54 iteracje dzielenia (53 bity wyniku + 1 guard bit)
        for (int i = 0; i < 54; i++) {
            quotient <<= 1;

            // Porównaj shiftedDividend z divisor
            if (Long.compareUnsigned(shiftedDividend, divisor) >= 0) {
                shiftedDividend -= divisor;
                quotient |= 1;
            }

            // Przesuń remainder w lewo dla następnej iteracji
            shiftedDividend <<= 1;
        }

        return quotient;
    }

    /**
     * Wyświetla szczegółową analizę liczby IEEE 754
     */
    public static void displayNumber(String label, IEEE754Double num) {
        System.out.println("\n" + label + ":");
        System.out.println("  Wartość dziesiętna: " + num.value);
        System.out.println("  Reprezentacja binarna: " + num.toBinaryString());
        System.out.println("  Znak: " + num.sign + " (" + (num.sign == 0 ? "+" : "-") + ")");
        System.out.println("  Wykładnik: " + num.exponent + " (bias=" + BIAS + ", rzeczywisty=" + (num.exponent - BIAS) + ")");
        System.out.println("  Mantysa: " + String.format("%" + MANTISSA_BITS + "s", Long.toBinaryString(num.mantissa)).replace(' ', '0'));

        if (num.isNaN()) {
            System.out.println("  Typ: NaN (Not a Number)");
        } else if (num.isInfinity()) {
            System.out.println("  Typ: " + (num.sign == 0 ? "+" : "-") + "Infinity");
        } else if (num.isZero()) {
            System.out.println("  Typ: " + (num.sign == 0 ? "+" : "-") + "Zero");
        } else if (num.isDenormalized()) {
            System.out.println("  Typ: Liczba zdenormalizowana");
        } else {
            System.out.println("  Typ: Liczba znormalizowana");
        }
    }

    /**
     * Główna funkcja symulatora
     */
    public static void runSimulator(Scanner scanner) {
        System.out.println("╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║  SYMULATOR DZIELENIA IEEE 754 DOUBLE PRECISION (64-bit)      ║");
        System.out.println("╚══════════════════════════════════════════════════════════════╝");

        double dividend, divisor;

        // Wczytanie dzielnej
        System.out.print("\nPodaj dzielną (liczba zmiennoprzecinkowa): ");
        while (!scanner.hasNextDouble()) {
            System.out.print("Błąd! Podaj poprawną liczbę: ");
            scanner.next();
        }
        dividend = scanner.nextDouble();

        // Wczytanie dzielnika
        System.out.print("Podaj dzielnik (liczba zmiennoprzecinkowa): ");
        while (!scanner.hasNextDouble()) {
            System.out.print("Błąd! Podaj poprawną liczbę: ");
            scanner.next();
        }
        divisor = scanner.nextDouble();
        scanner.nextLine(); // Konsumuj newline

        // Konwersja do formatu IEEE 754
        IEEE754Double num1 = new IEEE754Double(dividend);
        IEEE754Double num2 = new IEEE754Double(divisor);

        // Wyświetl analizę liczb wejściowych
        System.out.println("\n" + "═".repeat(64));
        System.out.println("ANALIZA LICZB WEJŚCIOWYCH");
        System.out.println("═".repeat(64));

        displayNumber("DZIELNA", num1);
        displayNumber("DZIELNIK", num2);

        // Wykonaj dzielenie
        System.out.println("\n" + "═".repeat(64));
        System.out.println("WYKONYWANIE DZIELENIA");
        System.out.println("═".repeat(64));

        IEEE754Double result = divide(num1, num2);

        // Weryfikacja z Java
        double javaResult = dividend / divisor;

        displayNumber("WYNIK SYMULACJI", result);

        System.out.println("\n" + "═".repeat(64));
        System.out.println("WERYFIKACJA");
        System.out.println("═".repeat(64));
        System.out.println("Wynik symulatora:  " + result.value);
        System.out.println("Wynik Java (ref):  " + javaResult);
        System.out.println("Zgodność: " + (result.value == javaResult ||
                (Double.isNaN(result.value) && Double.isNaN(javaResult)) ?
                "✓ TAK" : "✗ NIE"));
    }
}