package br.com.mailingmerger;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.JButton;
import java.util.Map;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Tema claro/escuro. As cores ficam em {@code resources/br/com/mailingmerger/temas}
 * e a escolha é lembrada para o usuário do Windows neste PC.
 */
final class Tema {

    private static final String CHAVE = "temaEscuro";
    private static final Preferences PREFS = Preferences.userRoot().node("br/com/mailingmerger");

    private Tema() {
    }

    /** Aplica o tema salvo. Deve ser chamado antes de criar a janela. */
    static void iniciar() {
        FlatLaf.registerCustomDefaultsSource("br.com.mailingmerger.temas");
        aplicar(PREFS.getBoolean(CHAVE, false));
    }

    static JButton criarBotao() {
        JButton botao = new JButton();
        atualizarTexto(botao);
        botao.addActionListener(e -> {
            boolean escuro = !FlatLaf.isLafDark();
            aplicar(escuro);
            FlatLaf.updateUI();
            atualizarTexto(botao);
            PREFS.putBoolean(CHAVE, escuro);
            try {
                PREFS.flush();
            } catch (BackingStoreException ignored) {
                // Sem permissão para salvar, o tema vale só até fechar o app.
            }
        });
        return botao;
    }

    private static void aplicar(boolean escuro) {
        FlatLaf.setGlobalExtraDefaults(Map.of("@accentColor", escuro ? "#3B82F6" : "#2563EB"));
        if (escuro) {
            FlatDarkLaf.setup();
        } else {
            FlatLightLaf.setup();
        }
    }

    private static void atualizarTexto(JButton botao) {
        botao.setText(FlatLaf.isLafDark() ? "Tema claro" : "Tema escuro");
    }

    /** Estilo de texto secundário, que acompanha o tema. */
    static void textoSecundario(javax.swing.JComponent componente) {
        componente.putClientProperty(FlatClientProperties.STYLE, "foreground: $App.textoSecundario");
    }
}
