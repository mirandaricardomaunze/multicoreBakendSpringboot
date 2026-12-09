package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.client.ApiClientException;
import mz.multicore.erp.desktop.client.AuthApiClient;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import org.junit.jupiter.api.Test;

import java.net.ConnectException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Falhar o login nunca mostra o endereço do servidor. */
class LoginFailureMessageTest {

    private static final String HOST = "api-segredo.example.internal";

    @Test
    void unreachableServerMessageDoesNotNameTheServer() {
        DesktopApiConfig config = new DesktopApiConfig("https://" + HOST + ":1");
        AuthApiClient client = new AuthApiClient(config);

        assertThatThrownBy(() -> client.login("admin", "senha"))
                .isInstanceOf(ApiClientException.class)
                .satisfies(ex -> assertThat(LoginDialog.loginFailureMessage(ex))
                        .doesNotContain(HOST)
                        .doesNotContain("http"));
    }

    @Test
    void technicalExceptionsAreReplacedByAPlainMessage() {
        String message = LoginDialog.loginFailureMessage(
                new ConnectException("Connection refused: " + HOST + "/10.0.0.5:8080"));

        assertThat(message).doesNotContain(HOST).doesNotContain("10.0.0.5");
    }

    @Test
    void serverExplanationsAreKept() {
        assertThat(LoginDialog.loginFailureMessage(new ApiClientException(401, "Utilizador ou senha incorrectos.")))
                .isEqualTo("Utilizador ou senha incorrectos.");
    }
}
