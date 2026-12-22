package meteorport.features.autologin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AutoLoginTest {

    @Test
    void thePromptsReadLikeTheMods() {
        assertThat(AutoLogin.REGISTER
                        .matcher("Use /register <password> <password>")
                        .find())
                .isTrue();
        assertThat(AutoLogin.REGISTER.matcher("Please /reg your account").find())
                .isTrue();
        assertThat(AutoLogin.REGISTER.matcher("/registerme now").find()).isFalse();
        assertThat(AutoLogin.LOGIN.matcher("Use /login <password>").find()).isTrue();
        assertThat(AutoLogin.LOGIN.matcher("type /log to enter").find()).isTrue();
        assertThat(AutoLogin.LOGIN.matcher("/loginow").find()).isFalse();
        assertThat(AutoLogin.REGISTER.matcher("Welcome to the server").find()).isFalse();
    }

    @Test
    void generatedPasswordsAreLettersAndDigitsOfTheModsLength() {
        String password = AutoLogin.generate(AutoLogin.PASSWORD_LENGTH);
        assertThat(password).hasSize(12).matches("[A-Za-z0-9]{12}");
        assertThat(AutoLogin.generate(20)).hasSize(20).matches("[A-Za-z0-9]{20}");
    }
}
