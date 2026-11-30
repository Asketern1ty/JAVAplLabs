import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class StringReflection {
    private static void changeString(String target, String replacement)
            throws ReflectiveOperationException {
        Field value = String.class.getDeclaredField("value");
        value.setAccessible(true);

        // Java 8: char[]; Java 9+: byte[] та поле coder.
        if (value.getType() == char[].class) {
            value.set(target, replacement.toCharArray());
        } else {
            value.set(target, ((byte[]) value.get(replacement)).clone());
            Field coder = String.class.getDeclaredField("coder");
            coder.setAccessible(true);
            coder.setByte(target, coder.getByte(replacement));
        }
        Field hash = String.class.getDeclaredField("hash");
        hash.setAccessible(true);
        hash.setInt(target, 0);
        try {
            Field hashIsZero = String.class.getDeclaredField("hashIsZero");
            hashIsZero.setAccessible(true);
            hashIsZero.setBoolean(target, false);
        } catch (NoSuchFieldException ignored) {
            // У старих версіях Java цього поля немає.
        }
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8.name())) {
            String literal = "Original literal for Lab 10";
            System.out.print("Enter a string: ");
            String input = new String(scanner.nextLine());

            System.out.println("Literal before: " + literal);
            changeString(literal, "Modified literal");
            System.out.println("Literal after:  " + literal);

            System.out.println("Input before: " + input);
            changeString(input, "Modified input");
            System.out.println("Input after:  " + input);
        }
    }
}
