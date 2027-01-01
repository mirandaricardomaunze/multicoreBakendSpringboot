package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import javax.swing.JComboBox;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Form controls come styled from {@link FormControls} (or a self-styled field such as MoneyField, or a factory such as
 * TableFilter.combo): a screen never creates a control and then styles it by hand (DRY, decision 2027-01-01).
 */
class FormControlsHarnessTest {

    private static final Pattern HAND_STYLE = Pattern.compile(
            "UIHelper\\.style(TextField|TextArea|ComboBox|Spinner|PasswordField)\\(\\s*([^)]*)\\)");
    /** A control that styles itself: a subclass ("this") or a table cell editor (its own component). */
    private static final Pattern SELF = Pattern.compile("this\\b|\\(JTextField\\b");

    @Test
    void fc01_screensNeverStyleAControlByHand() throws IOException {
        Path root = Files.isDirectory(Path.of("src/main/java")) ? Path.of("src/main/java") : Path.of("desktop/src/main/java");
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                if (file.toString().replace('\\', '/').contains("/gui/components/")) continue;
                String source = Files.readString(file);
                Matcher call = HAND_STYLE.matcher(source);
                while (call.find()) {
                    if (SELF.matcher(call.group(2).trim()).lookingAt()) continue;
                    offenders.add(file.getFileName() + ": " + call.group() + " — usar FormControls."
                            + factoryFor(call.group(1)) + "(...)");
                }
            }
        }
        assertThat(offenders).as("criar o controlo já estilizado com FormControls").isEmpty();
    }

    @Test
    void fc02_theFactoriesStyleWhatTheyCreate() {
        JTextField text = FormControls.text("x");
        assertThat(text.getBackground()).isEqualTo(UIHelper.FIELD_BG);
        assertThat(text.getFont()).isEqualTo(Typography.EMPHASIS);
        JPasswordField password = FormControls.password();
        assertThat(password.getFont()).isEqualTo(Typography.EMPHASIS);
        assertThat(password.getClientProperty("JTextField.showClearButton")).as("a senha não tem botão de limpar").isNull();
        JComboBox<String> combo = FormControls.combo("A", "B");
        assertThat(combo.getItemCount()).isEqualTo(2);
        assertThat(combo.getFont()).isEqualTo(Typography.EMPHASIS);
        assertThat(FormControls.spinner(new SpinnerNumberModel(1, 0, 9, 1)).getFont()).isEqualTo(Typography.EMPHASIS);
        assertThat(FormControls.area(3, 20).getFont()).isEqualTo(Typography.EMPHASIS);
    }

    private static String factoryFor(String kind) {
        return switch (kind) {
            case "TextField" -> "text";
            case "PasswordField" -> "password";
            case "TextArea" -> "area";
            case "ComboBox" -> "combo";
            default -> "spinner";
        };
    }
}
