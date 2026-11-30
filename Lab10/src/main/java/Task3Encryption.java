import java.io.*;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Scanner;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

class EncryptWriter extends FilterWriter {
    private final int key;

    EncryptWriter(Writer out, char keyChar) {
        super(out);
        key = keyChar;
    }

    @Override
    public void write(int c) throws IOException {
        super.write((char) (c + key));
    }
}

class DecryptReader extends FilterReader {
    private final int key;

    DecryptReader(Reader in, char keyChar) {
        super(in);
        key = keyChar;
    }

    @Override
    public int read() throws IOException {
        int c = super.read();
        return c == -1 ? -1 : (char) (c - key);
    }
}

public class Task3Encryption {
    private static final Logger LOGGER =
            LogManager.getLogger(Task3Encryption.class);

    private static final String ORIGINAL =
            "Secret message for encryption";

    private static ResourceBundle messages =
            ResourceBundle.getBundle("location.messages", Locale.ENGLISH);

    private static String text(String key) {
        return messages.getString(key);
    }

    private static void encrypt(Path path, char key) throws IOException {
        try (DataOutputStream data =
                     new DataOutputStream(Files.newOutputStream(path));

             EncryptWriter writer = new EncryptWriter(new Writer() {
                 @Override
                 public void write(char[] c, int off, int len)
                         throws IOException {
                     for (int i = off; i < off + len; i++) {
                         data.writeChar(c[i]);
                     }
                 }

                 @Override
                 public void flush() throws IOException {
                     data.flush();
                 }

                 @Override
                 public void close() throws IOException {
                     data.close();
                 }
             }, key)) {

            for (char c : ORIGINAL.toCharArray()) {
                writer.write(c);
            }
        }
    }

    private static String decrypt(Path path, char key) throws IOException {
        if (Files.size(path) % 2 != 0) {
            throw new IOException("Invalid encrypted file");
        }

        try (DataInputStream data =
                     new DataInputStream(Files.newInputStream(path));

             DecryptReader reader = new DecryptReader(new Reader() {
                 @Override
                 public int read(char[] c, int off, int len)
                         throws IOException {

                     if (len == 0) return 0;

                     int i = 0;

                     try {
                         for (; i < len; i++) {
                             c[off + i] = data.readChar();
                         }
                     } catch (EOFException e) {
                         return i == 0 ? -1 : i;
                     }

                     return i;
                 }

                 @Override
                 public void close() throws IOException {
                     data.close();
                 }
             }, key)) {

            StringBuilder result = new StringBuilder();
            int c;

            while ((c = reader.read()) != -1) {
                result.append((char) c);
            }

            return result.toString();
        }
    }

    private static void process(Scanner scanner) {
        System.out.print(text("path"));
        String file = scanner.nextLine();

        System.out.print(text("key"));
        String key = scanner.nextLine();

        if (file.isBlank() || key.length() != 1) {
            LOGGER.warn("Invalid path or key");
            System.out.println(text("invalidInput"));
            return;
        }

        try {
            Path path = Path.of(file);

            LOGGER.debug("Processing file: {}", path);

            encrypt(path, key.charAt(0));

            LOGGER.info("Encryption completed");
            System.out.println(text("encrypted"));

            String result = decrypt(path, key.charAt(0));

            LOGGER.info("Decryption completed; match: {}",
                    ORIGINAL.equals(result));

            System.out.println(text("decrypted") + result);

        } catch (IOException | IllegalArgumentException e) {
            LOGGER.error("File operation failed", e);
            System.out.println(text("error") + e.getMessage());
        }
    }

    private static void selectLanguage(Scanner scanner) {
        System.out.println("1. English / 2. Українська");

        String choice = scanner.nextLine();
        Locale locale;

        if (choice.equals("1")) {
            locale = Locale.ENGLISH;
        } else if (choice.equals("2")) {
            locale = Locale.forLanguageTag("uk");
        } else {
            System.out.println(text("invalidOption"));
            LOGGER.warn("Unknown language option");
            return;
        }

        messages = ResourceBundle.getBundle(
                "location.messages", locale);

        LOGGER.info("Language changed to {}", locale);
    }

    public static void main(String[] args) {
        // Налаштування кодування консолі
        Console console = System.console();

        Charset terminalCharset = Charset.forName(
                System.getProperty(
                        "lab.console.encoding",
                        console != null
                                ? console.charset().name()
                                : System.getProperty(
                                        "stdout.encoding", "UTF-8")
                )
        );

        System.setOut(new PrintStream(
                new FileOutputStream(FileDescriptor.out),
                true,
                terminalCharset
        ));

        System.setErr(new PrintStream(
                new FileOutputStream(FileDescriptor.err),
                true,
                terminalCharset
        ));

        LOGGER.info("Application started");
        LOGGER.trace("TRACE demonstration: filtered by root level");

        try (Scanner scanner = new Scanner(System.in, terminalCharset)) {
            while (true) {
                System.out.println("\n" + text("menu"));
                System.out.println(text("option1"));
                System.out.println(text("option2"));
                System.out.println(text("option0"));
                System.out.print(text("choose"));

                if (!scanner.hasNextLine()) break;

                switch (scanner.nextLine()) {
                    case "1" -> process(scanner);

                    case "2" -> selectLanguage(scanner);

                    case "0" -> {
                        System.out.println(text("exit"));
                        LOGGER.info("Application stopped");
                        return;
                    }

                    default -> {
                        LOGGER.warn("Unknown menu option");
                        System.out.println(text("invalidOption"));
                    }
                }
            }
        }
    }
}