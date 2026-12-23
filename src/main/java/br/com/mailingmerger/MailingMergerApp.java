package br.com.mailingmerger;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.util.SystemFileChooser;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.TransferHandler;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Interface Swing para consolidar mailings CSV usando os nomes dos cabeçalhos.
 * O cabeçalho de saída vem de um dos arquivos selecionados na interface.
 */
public class MailingMergerApp extends JFrame {

    private final DefaultListModel<Path> fileModel = new DefaultListModel<>();
    private final JList<Path> fileList = new ListaArquivos(fileModel);
    private final DefaultComboBoxModel<Path> headerModel = new DefaultComboBoxModel<>();
    private final JComboBox<Path> headerFileCombo = new JComboBox<>(headerModel);
    private final JTextField outputField = new JTextField();
    private final JTextArea logArea = new JTextArea();
    private final JLabel countLabel = new JLabel();
    private final JLabel statusLabel = new JLabel("Adicione os arquivos CSV que deseja juntar.");
    private final JProgressBar progressBar = new JProgressBar();
    private final JButton addFilesButton = new JButton("Adicionar CSVs");
    private final JButton addFolderButton = new JButton("Adicionar pasta");
    private final JButton removeButton = new JButton("Remover selecionados");
    private final JButton clearButton = new JButton("Limpar lista");
    private final JButton outputButton = new JButton("Escolher...");
    private final JButton mergeButton = new JButton("Juntar mailings");
    private boolean busy;

    public MailingMergerApp() {
        super("Consolidador de Mailings CSV");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(860, 580));
        setSize(1000, 660);
        setLocationRelativeTo(null);
        setIconImages(carregarIcones());

        fileList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        fileList.setCellRenderer(new ArquivoRenderer(true));
        fileList.setFixedCellHeight(46);
        headerFileCombo.setRenderer(new ArquivoRenderer(false));
        // Evita que nomes de arquivo longos alarguem a coluna da direita.
        headerFileCombo.setPrototypeDisplayValue(Path.of("mailing.csv"));

        logArea.setEditable(false);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setMargin(new Insets(8, 10, 8, 10));
        logArea.putClientProperty(FlatClientProperties.STYLE_CLASS, "small");

        outputField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                "Onde salvar o arquivo final");
        mergeButton.putClientProperty(FlatClientProperties.STYLE,
                "font: bold +2; margin: 9,28,9,28; borderWidth: 0;"
                        + "background: #2563EB; foreground: #ffffff;"
                        + "hoverBackground: #1D4ED8; pressedBackground: #1E40AF");

        JPanel conteudo = new JPanel(new BorderLayout(0, 16));
        conteudo.putClientProperty(FlatClientProperties.STYLE, "background: $App.fundo");
        conteudo.setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));
        conteudo.add(buildHeader(), BorderLayout.NORTH);
        conteudo.add(buildMainPanel(), BorderLayout.CENTER);
        conteudo.add(buildBottomPanel(), BorderLayout.SOUTH);
        setContentPane(conteudo);

        addFilesButton.addActionListener(e -> escolherArquivos());
        addFolderButton.addActionListener(e -> escolherPasta());
        removeButton.addActionListener(e -> removerSelecionados());
        clearButton.addActionListener(e -> limparLista());
        outputButton.addActionListener(e -> escolherDestino());
        mergeButton.addActionListener(e -> iniciarConsolidacao());
        fileList.addListSelectionListener(e -> atualizarBotoes());

        TransferHandler soltarArquivos = new SoltarArquivosHandler();
        conteudo.setTransferHandler(soltarArquivos);
        fileList.setTransferHandler(soltarArquivos);

        atualizarBotoes();
        appendLog("Pronto. Os CSVs podem usar ponto e vírgula (;) ou vírgula (,).");
        appendLog("O resultado seguirá os cabeçalhos do arquivo-modelo selecionado.");
    }

    private static List<Image> carregarIcones() {
        List<Image> icones = new ArrayList<>();
        for (int tamanho : new int[] {16, 32, 48, 256}) {
            var url = MailingMergerApp.class.getResource("/icones/icone-" + tamanho + ".png");
            if (url != null) {
                icones.add(new ImageIcon(url).getImage());
            }
        }
        return icones;
    }

    private JComponent buildHeader() {
        JPanel panel = new JPanel(new BorderLayout(0, 2));
        panel.setOpaque(false);
        JLabel title = new JLabel("Juntar mailings CSV");
        title.putClientProperty(FlatClientProperties.STYLE_CLASS, "h1");
        panel.add(title, BorderLayout.NORTH);
        panel.add(textoSecundario(
                "Selecione os arquivos, escolha o CSV que define as colunas e indique onde salvar."),
                BorderLayout.CENTER);

        JPanel canto = new JPanel(new GridBagLayout());
        canto.setOpaque(false);
        canto.add(Tema.criarBotao());
        JPanel cabecalho = new JPanel(new BorderLayout(16, 0));
        cabecalho.setOpaque(false);
        cabecalho.add(panel, BorderLayout.CENTER);
        cabecalho.add(canto, BorderLayout.EAST);
        return cabecalho;
    }

    private JComponent buildMainPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;

        c.gridx = 0;
        c.gridheight = 3;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 0, 16);
        panel.add(buildFilesCard(), c);

        c.gridx = 1;
        c.gridheight = 1;
        c.weightx = 0;
        c.weighty = 0;
        c.insets = new Insets(0, 0, 16, 0);
        panel.add(buildHeaderFileCard(), c);

        c.gridy = 1;
        panel.add(buildOutputCard(), c);

        c.gridy = 2;
        c.weighty = 1;
        c.insets = new Insets(0, 0, 0, 0);
        panel.add(buildLogCard(), c);
        return panel;
    }

    private JComponent buildFilesCard() {
        JPanel card = card();

        JPanel topo = new JPanel(new BorderLayout());
        topo.setOpaque(false);
        topo.add(tituloCard("1. Arquivos"), BorderLayout.WEST);
        Tema.textoSecundario(countLabel);
        topo.add(countLabel, BorderLayout.EAST);
        card.add(topo, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(fileList);
        scroll.setPreferredSize(new Dimension(420, 200));
        card.add(scroll, BorderLayout.CENTER);

        JPanel botoes = new JPanel(new BorderLayout());
        botoes.setOpaque(false);
        botoes.add(linhaBotoes(FlowLayout.LEFT, addFilesButton, addFolderButton), BorderLayout.WEST);
        botoes.add(linhaBotoes(FlowLayout.RIGHT, removeButton, clearButton), BorderLayout.EAST);
        card.add(botoes, BorderLayout.SOUTH);
        return card;
    }

    private JComponent buildHeaderFileCard() {
        JPanel card = card();
        card.add(tituloCard("2. Modelo das colunas"), BorderLayout.NORTH);
        card.add(headerFileCombo, BorderLayout.CENTER);
        card.add(textoSecundario("O resultado terá as colunas deste arquivo."), BorderLayout.SOUTH);
        return card;
    }

    private JComponent buildOutputCard() {
        JPanel card = card();
        card.add(tituloCard("3. Salvar resultado em"), BorderLayout.NORTH);
        JPanel linha = new JPanel(new BorderLayout(8, 0));
        linha.setOpaque(false);
        outputField.setColumns(18);
        linha.add(outputField, BorderLayout.CENTER);
        linha.add(outputButton, BorderLayout.EAST);
        card.add(linha, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildLogCard() {
        JPanel card = card();
        card.add(tituloCard("Andamento"), BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(logArea);
        scroll.setPreferredSize(new Dimension(320, 100));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildBottomPanel() {
        JPanel panel = new JPanel(new BorderLayout(24, 0));
        panel.setOpaque(false);
        JPanel andamento = new JPanel(new GridBagLayout());
        andamento.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        andamento.add(statusLabel, c);
        andamento.add(Box.createVerticalStrut(8), c);
        andamento.add(progressBar, c);
        panel.add(andamento, BorderLayout.CENTER);
        panel.add(mergeButton, BorderLayout.EAST);
        return panel;
    }

    private static JPanel card() {
        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        card.putClientProperty(FlatClientProperties.STYLE, "arc: 16; background: $App.cartao");
        return card;
    }

    private static JLabel tituloCard(String texto) {
        JLabel label = new JLabel(texto);
        label.putClientProperty(FlatClientProperties.STYLE_CLASS, "h4");
        return label;
    }

    private static JLabel textoSecundario(String texto) {
        JLabel label = new JLabel(texto);
        Tema.textoSecundario(label);
        return label;
    }

    private static JPanel linhaBotoes(int alinhamento, JButton... botoes) {
        FlowLayout layout = new FlowLayout(alinhamento, 8, 0);
        JPanel linha = new JPanel(layout);
        linha.setOpaque(false);
        // Compensa o espaço que o FlowLayout coloca nas laterais.
        linha.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, -8));
        for (JButton botao : botoes) {
            linha.add(botao);
        }
        return linha;
    }

    private void escolherArquivos() {
        SystemFileChooser chooser = csvChooser();
        chooser.setDialogTitle("Selecione os mailings CSV");
        chooser.setMultiSelectionEnabled(true);
        if (chooser.showOpenDialog(this) == SystemFileChooser.APPROVE_OPTION) {
            adicionarArquivos(Arrays.stream(chooser.getSelectedFiles())
                    .map(File::toPath).toList());
        }
    }

    private void escolherPasta() {
        SystemFileChooser chooser = new SystemFileChooser();
        chooser.setDialogTitle("Selecione uma pasta que contém CSVs");
        chooser.setFileSelectionMode(SystemFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) != SystemFileChooser.APPROVE_OPTION) {
            return;
        }

        try {
            adicionarArquivos(listarCsvs(chooser.getSelectedFile().toPath()));
        } catch (IOException ex) {
            mostrarErro("Não foi possível listar a pasta: " + ex.getMessage());
        }
    }

    private static List<Path> listarCsvs(Path pasta) throws IOException {
        try (Stream<Path> stream = Files.list(pasta)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString()
                            .toLowerCase(Locale.ROOT).endsWith(".csv"))
                    .sorted((a, b) -> a.getFileName().toString()
                            .compareToIgnoreCase(b.getFileName().toString()))
                    .toList();
        }
    }

    /** Abre o diálogo nativo do Windows, o mesmo do Explorador de Arquivos atual. */
    private SystemFileChooser csvChooser() {
        SystemFileChooser chooser = new SystemFileChooser();
        chooser.setFileFilter(new SystemFileChooser.FileNameExtensionFilter(
                "Arquivos CSV (*.csv)", "csv"));
        return chooser;
    }

    private void adicionarArquivos(List<Path> arquivos) {
        int adicionados = 0;
        Set<Path> atuais = new HashSet<>();
        for (int i = 0; i < fileModel.size(); i++) {
            atuais.add(fileModel.get(i).toAbsolutePath().normalize());
        }

        for (Path caminho : arquivos) {
            Path caminhoAbsoluto = caminho.toAbsolutePath().normalize();
            if (!Files.isRegularFile(caminhoAbsoluto)
                    || !caminhoAbsoluto.getFileName().toString()
                    .toLowerCase(Locale.ROOT).endsWith(".csv")) {
                continue;
            }
            if (atuais.add(caminhoAbsoluto)) {
                fileModel.addElement(caminhoAbsoluto);
                adicionados++;
            }
        }

        atualizarArquivosModelo();
        if (fileModel.size() > 0 && outputField.getText().isBlank()) {
            Path pasta = fileModel.get(0).getParent();
            outputField.setText(pasta.resolve("mailing_consolidado.csv").toString());
        }
        appendLog(adicionados + " arquivo(s) adicionado(s). Total: " + fileModel.size() + ".");
    }

    private void removerSelecionados() {
        int[] indices = fileList.getSelectedIndices();
        if (indices.length == 0) {
            return;
        }
        for (int i = indices.length - 1; i >= 0; i--) {
            fileModel.remove(indices[i]);
        }
        atualizarArquivosModelo();
        appendLog("Arquivo(s) removido(s) da lista.");
    }

    private void limparLista() {
        fileModel.clear();
        atualizarArquivosModelo();
        appendLog("Lista de arquivos limpa.");
    }

    private void atualizarArquivosModelo() {
        atualizarBotoes();
        Path atual = (Path) headerFileCombo.getSelectedItem();
        headerModel.removeAllElements();
        for (int i = 0; i < fileModel.size(); i++) {
            headerModel.addElement(fileModel.get(i));
        }
        if (atual != null) {
            for (int i = 0; i < headerModel.getSize(); i++) {
                if (headerModel.getElementAt(i).equals(atual)) {
                    headerFileCombo.setSelectedIndex(i);
                    return;
                }
            }
        }
        if (headerModel.getSize() > 0) {
            headerFileCombo.setSelectedIndex(0);
        }
    }

    private void escolherDestino() {
        SystemFileChooser chooser = csvChooser();
        chooser.setDialogTitle("Salvar mailing consolidado");
        chooser.setSelectedFile(Path.of(outputField.getText().isBlank()
                ? "mailing_consolidado.csv" : outputField.getText()).toFile());
        if (chooser.showSaveDialog(this) == SystemFileChooser.APPROVE_OPTION) {
            Path destino = chooser.getSelectedFile().toPath();
            String nome = destino.getFileName().toString();
            if (!nome.toLowerCase(Locale.ROOT).endsWith(".csv")) {
                destino = destino.resolveSibling(nome + ".csv");
            }
            outputField.setText(destino.toAbsolutePath().normalize().toString());
        }
    }

    private void iniciarConsolidacao() {
        if (fileModel.size() < 1) {
            mostrarErro("Adicione pelo menos um arquivo CSV.");
            return;
        }
        Path modelo = (Path) headerFileCombo.getSelectedItem();
        if (modelo == null) {
            mostrarErro("Escolha qual arquivo define os cabeçalhos.");
            return;
        }
        if (outputField.getText().isBlank()) {
            mostrarErro("Escolha o local do arquivo consolidado.");
            return;
        }

        List<Path> arquivos = new ArrayList<>();
        for (int i = 0; i < fileModel.size(); i++) {
            arquivos.add(fileModel.get(i));
        }
        Path saida = Path.of(outputField.getText().trim()).toAbsolutePath().normalize();
        if (!saida.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            mostrarErro("O arquivo de saída precisa terminar em .csv.");
            return;
        }
        for (Path arquivo : arquivos) {
            if (arquivo.toAbsolutePath().normalize().equals(saida)) {
                mostrarErro("O arquivo de saída não pode ser um dos CSVs de entrada. Escolha outro nome.");
                return;
            }
        }

        setBusy(true);
        logArea.setText("");
        statusLabel.setText("Consolidando os arquivos...");
        progressBar.setIndeterminate(true);

        SwingWorker<Resultado, String> worker = new SwingWorker<>() {
            @Override
            protected Resultado doInBackground() throws Exception {
                return consolidar(arquivos, modelo, saida, this::publish);
            }

            @Override
            protected void process(List<String> mensagens) {
                mensagens.forEach(MailingMergerApp.this::appendLog);
            }

            @Override
            protected void done() {
                progressBar.setIndeterminate(false);
                setBusy(false);
                try {
                    Resultado resultado = get();
                    progressBar.setValue(100);
                    statusLabel.setText("Concluído: " + resultado.totalLinhas + " linha(s) de dados.");
                    appendLog("");
                    appendLog("Arquivo gerado: " + saida);
                    JOptionPane.showMessageDialog(MailingMergerApp.this,
                            "Consolidação concluída!\n\nArquivos: " + resultado.arquivosProcessados
                                    + "\nLinhas de dados: " + resultado.totalLinhas
                                    + "\nSaída: " + saida,
                            "Sucesso", JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    falha("Processamento interrompido.");
                } catch (ExecutionException ex) {
                    Throwable causa = ex.getCause() == null ? ex : ex.getCause();
                    falha(causa.getMessage() == null ? causa.toString() : causa.getMessage());
                }
            }
        };
        worker.execute();
    }

    private Resultado consolidar(List<Path> arquivos, Path arquivoModelo,
                                 Path saida, Consumer<String> log) throws IOException {
        if (!arquivos.contains(arquivoModelo)) {
            throw new IOException("O arquivo-modelo precisa estar na lista de mailings.");
        }
        Path pastaSaida = saida.getParent();
        if (pastaSaida != null) {
            Files.createDirectories(pastaSaida);
        }

        log.accept("Lendo cabeçalhos do arquivo-modelo: " + arquivoModelo.getFileName());
        Charset charsetModelo = detectarCharset(arquivoModelo);
        char delimitadorSaida = detectarDelimitador(arquivoModelo, charsetModelo);
        List<String> cabecalhosFinais = lerCabecalhos(arquivoModelo, charsetModelo, delimitadorSaida);
        validarCabecalhosModelo(cabecalhosFinais, arquivoModelo);

        log.accept("Cabeçalhos definidos: " + cabecalhosFinais.size());
        log.accept("Separador do arquivo final: " + nomeDelimitador(delimitadorSaida));

        Path temporario = Files.createTempFile(pastaSaida,
                "mailing-consolidacao-", ".tmp");
        long totalLinhas = 0;
        int arquivosProcessados = 0;
        boolean finalizado = false;

        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporario,
                    StandardCharsets.UTF_8, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                // BOM UTF-8 ajuda o Excel a reconhecer acentos corretamente.
                writer.write('\uFEFF');
                CSVFormat formatoSaida = CSVFormat.DEFAULT.builder()
                        .setDelimiter(delimitadorSaida)
                        .get();
                try (CSVPrinter printer = new CSVPrinter(writer, formatoSaida)) {
                    printer.printRecord(cabecalhosFinais);

                    Set<String> cabecalhosModeloNormalizados = new HashSet<>();
                    for (String header : cabecalhosFinais) {
                        cabecalhosModeloNormalizados.add(normalizarCabecalho(header));
                    }

                    for (Path arquivo : arquivos) {
                        log.accept("Processando: " + arquivo.getFileName());
                        Charset charset = detectarCharset(arquivo);
                        char delimitador = detectarDelimitador(arquivo, charset);
                        CSVFormat formatoEntrada = CSVFormat.DEFAULT.builder()
                                .setDelimiter(delimitador)
                                .setIgnoreEmptyLines(true)
                                .get();

                        try (Reader reader = new InputStreamReader(
                                Files.newInputStream(arquivo), charset);
                             CSVParser parser = CSVParser.parse(reader, formatoEntrada)) {

                            var iterator = parser.iterator();
                            if (!iterator.hasNext()) {
                                throw new IOException("O arquivo está vazio: " + arquivo.getFileName());
                            }
                            CSVRecord registroCabecalho = iterator.next();
                            List<String> cabecalhosOriginais = limparCabecalhos(registroCabecalho);
                            Map<String, Integer> indicePorCabecalho = new HashMap<>();
                            Set<String> vistos = new HashSet<>();
                            int duplicados = 0;
                            for (int i = 0; i < cabecalhosOriginais.size(); i++) {
                                String normalizado = normalizarCabecalho(cabecalhosOriginais.get(i));
                                if (normalizado.isBlank()) {
                                    continue;
                                }
                                if (vistos.add(normalizado)) {
                                    indicePorCabecalho.put(normalizado, i);
                                } else {
                                    duplicados++;
                                }
                            }

                            int[] indices = new int[cabecalhosFinais.size()];
                            int ausentes = 0;
                            for (int i = 0; i < cabecalhosFinais.size(); i++) {
                                Integer indice = indicePorCabecalho.get(
                                        normalizarCabecalho(cabecalhosFinais.get(i)));
                                indices[i] = indice == null ? -1 : indice;
                                if (indice == null) {
                                    ausentes++;
                                }
                            }

                            int extras = 0;
                            for (String cabecalho : vistos) {
                                if (!cabecalhosModeloNormalizados.contains(cabecalho)) {
                                    extras++;
                                }
                            }
                            if (ausentes > 0 || extras > 0 || duplicados > 0) {
                                log.accept("  Aviso: " + ausentes + " coluna(s) do modelo ausente(s), "
                                        + extras + " coluna(s) extra(s) ignorada(s), "
                                        + duplicados + " cabeçalho(s) duplicado(s).");
                            }

                            long linhasArquivo = 0;
                            while (iterator.hasNext()) {
                                CSVRecord record = iterator.next();
                                List<String> linha = new ArrayList<>(indices.length);
                                for (int indice : indices) {
                                    if (indice >= 0 && indice < record.size()) {
                                        linha.add(record.get(indice));
                                    } else {
                                        linha.add("");
                                    }
                                }
                                printer.printRecord(linha);
                                linhasArquivo++;
                            }
                            totalLinhas += linhasArquivo;
                            arquivosProcessados++;
                            log.accept("  " + linhasArquivo + " linha(s) adicionada(s).");
                        } catch (IllegalStateException ex) {
                            throw new IOException("Falha ao interpretar " + arquivo.getFileName()
                                    + ". Verifique se o CSV tem cabeçalhos válidos e linhas consistentes.", ex);
                        }
                    }
                }
            }

            try {
                Files.move(temporario, saida, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporario, saida, StandardCopyOption.REPLACE_EXISTING);
            }
            finalizado = true;
        } finally {
            if (!finalizado) {
                Files.deleteIfExists(temporario);
            }
        }

        return new Resultado(arquivosProcessados, totalLinhas);
    }

    private List<String> lerCabecalhos(Path arquivo, Charset charset, char delimitador)
            throws IOException {
        CSVFormat formato = CSVFormat.DEFAULT.builder()
                .setDelimiter(delimitador)
                .setIgnoreEmptyLines(true)
                .get();
        try (Reader reader = new InputStreamReader(Files.newInputStream(arquivo), charset);
             CSVParser parser = CSVParser.parse(reader, formato)) {
            var iterator = parser.iterator();
            if (!iterator.hasNext()) {
                throw new IOException("O arquivo-modelo está vazio.");
            }
            return limparCabecalhos(iterator.next());
        } catch (IllegalStateException ex) {
            throw new IOException("Não foi possível ler o cabeçalho do arquivo-modelo: "
                    + arquivo.getFileName(), ex);
        }
    }

    private static List<String> limparCabecalhos(CSVRecord record) {
        List<String> cabecalhos = new ArrayList<>(record.size());
        for (int i = 0; i < record.size(); i++) {
            cabecalhos.add(limparCabecalho(record.get(i)));
        }
        return cabecalhos;
    }

    private static void validarCabecalhosModelo(List<String> cabecalhos, Path arquivo)
            throws IOException {
        if (cabecalhos.isEmpty()) {
            throw new IOException("O arquivo-modelo não tem cabeçalhos: " + arquivo.getFileName());
        }
        Set<String> vistos = new HashSet<>();
        for (String cabecalho : cabecalhos) {
            String normalizado = normalizarCabecalho(cabecalho);
            if (normalizado.isBlank()) {
                throw new IOException("Existe um cabeçalho vazio no arquivo-modelo: "
                        + arquivo.getFileName());
            }
            if (!vistos.add(normalizado)) {
                throw new IOException("O arquivo-modelo tem cabeçalhos duplicados: '"
                        + cabecalho + "'. Corrija os nomes das colunas e tente novamente.");
            }
        }
    }

    private static String limparCabecalho(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.replace("\uFEFF", "").trim();
    }

    private static String normalizarCabecalho(String texto) {
        String limpo = limparCabecalho(texto);
        String semAcentos = Normalizer.normalize(limpo, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return semAcentos.toLowerCase(Locale.ROOT);
    }

    private static Charset detectarCharset(Path arquivo) throws IOException {
        byte[] inicio = new byte[3];
        int lidos;
        try (InputStream input = Files.newInputStream(arquivo)) {
            lidos = input.read(inicio);
        }
        if (lidos >= 3 && (inicio[0] & 0xFF) == 0xEF
                && (inicio[1] & 0xFF) == 0xBB && (inicio[2] & 0xFF) == 0xBF) {
            return StandardCharsets.UTF_8;
        }
        if (lidos >= 2 && (inicio[0] & 0xFF) == 0xFF && (inicio[1] & 0xFF) == 0xFE) {
            return StandardCharsets.UTF_16LE;
        }
        if (lidos >= 2 && (inicio[0] & 0xFF) == 0xFE && (inicio[1] & 0xFF) == 0xFF) {
            return StandardCharsets.UTF_16BE;
        }

        // CSV exportado pelo Excel pode estar em UTF-8 ou ANSI/Windows-1252.
        try (Reader reader = new InputStreamReader(Files.newInputStream(arquivo),
                StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT))) {
            char[] buffer = new char[8192];
            while (reader.read(buffer) != -1) {
                // A leitura inteira valida a codificação sem guardar o arquivo na memória.
            }
            return StandardCharsets.UTF_8;
        } catch (CharacterCodingException ex) {
            return Charset.forName("windows-1252");
        }
    }

    private static char detectarDelimitador(Path arquivo, Charset charset) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(arquivo, charset)) {
            String linha = reader.readLine();
            if (linha == null) {
                return ';';
            }
            linha = linha.replace("\uFEFF", "");
            int pontoVirgula = 0;
            int virgula = 0;
            int tab = 0;
            boolean dentroAspas = false;
            for (int i = 0; i < linha.length(); i++) {
                char c = linha.charAt(i);
                if (c == '"') {
                    if (dentroAspas && i + 1 < linha.length() && linha.charAt(i + 1) == '"') {
                        i++;
                    } else {
                        dentroAspas = !dentroAspas;
                    }
                } else if (!dentroAspas) {
                    if (c == ';') pontoVirgula++;
                    else if (c == ',') virgula++;
                    else if (c == '\t') tab++;
                }
            }
            if (tab > pontoVirgula && tab > virgula) return '\t';
            return virgula > pontoVirgula ? ',' : ';';
        }
    }

    private static String nomeDelimitador(char delimiter) {
        return switch (delimiter) {
            case ',' -> "vírgula (, )";
            case '\t' -> "tabulação";
            default -> "ponto e vírgula (;)";
        };
    }

    private void setBusy(boolean busy) {
        this.busy = busy;
        addFilesButton.setEnabled(!busy);
        addFolderButton.setEnabled(!busy);
        outputButton.setEnabled(!busy);
        headerFileCombo.setEnabled(!busy);
        mergeButton.setEnabled(!busy);
        fileList.setEnabled(!busy);
        atualizarBotoes();
    }

    private void atualizarBotoes() {
        int total = fileModel.size();
        countLabel.setText(total == 0 ? "" : total == 1 ? "1 arquivo" : total + " arquivos");
        removeButton.setEnabled(!busy && !fileList.isSelectionEmpty());
        clearButton.setEnabled(!busy && total > 0);
    }

    private void appendLog(String mensagem) {
        logArea.append(mensagem + System.lineSeparator());
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private void mostrarErro(String mensagem) {
        JOptionPane.showMessageDialog(this, mensagem, "Atenção", JOptionPane.WARNING_MESSAGE);
    }

    private void falha(String mensagem) {
        statusLabel.setText("Não foi possível concluir a consolidação.");
        progressBar.setValue(0);
        appendLog("ERRO: " + mensagem);
        JOptionPane.showMessageDialog(this,
                "Não foi possível juntar os arquivos.\n\n" + mensagem
                        + "\n\nConfira os detalhes no quadro Andamento.",
                "Erro", JOptionPane.ERROR_MESSAGE);
    }

    private record Resultado(int arquivosProcessados, long totalLinhas) { }

    /** Lista que mostra uma orientação enquanto está vazia. */
    private static final class ListaArquivos extends JList<Path> {
        ListaArquivos(DefaultListModel<Path> model) {
            super(model);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getModel().getSize() > 0) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(UIManager.getColor("App.textoSecundario"));
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            String[] linhas = {"Arraste arquivos ou pastas para cá", "ou use os botões abaixo"};
            int y = (getHeight() - fm.getHeight() * linhas.length) / 2 + fm.getAscent();
            for (String linha : linhas) {
                g2.drawString(linha, (getWidth() - fm.stringWidth(linha)) / 2, y);
                y += fm.getHeight();
            }
            g2.dispose();
        }
    }

    /** Mostra o nome do arquivo e, na lista principal, também a pasta. */
    private static final class ArquivoRenderer extends DefaultListCellRenderer {
        private final JPanel painel = new JPanel(new BorderLayout());
        private final JLabel pasta = new JLabel();
        private final boolean mostrarPasta;

        ArquivoRenderer(boolean mostrarPasta) {
            this.mostrarPasta = mostrarPasta;
            pasta.putClientProperty(FlatClientProperties.STYLE_CLASS, "small");
        }

        @Override
        public Component getListCellRendererComponent(
                JList<?> list, Object value, int index,
                boolean isSelected, boolean cellHasFocus) {
            JLabel label = (JLabel) super.getListCellRendererComponent(
                    list, value, index, isSelected, cellHasFocus);
            if (!(value instanceof Path path)) {
                return label;
            }
            String caminho = path.toAbsolutePath().toString();
            // Impede que um nome iniciado por <html> seja interpretado como marcação.
            label.putClientProperty("html.disable", Boolean.TRUE);
            label.setText(path.getFileName().toString());
            label.setToolTipText(caminho);
            if (!mostrarPasta) {
                return label;
            }
            label.setBorder(null);
            label.setOpaque(false);
            pasta.setText(String.valueOf(path.toAbsolutePath().getParent()));
            pasta.setForeground(isSelected
                    ? label.getForeground() : UIManager.getColor("App.textoSecundario"));
            painel.setBackground(label.getBackground());
            painel.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
            painel.setToolTipText(caminho);
            painel.add(label, BorderLayout.CENTER);
            painel.add(pasta, BorderLayout.SOUTH);
            return painel;
        }
    }

    /** Permite arrastar CSVs e pastas do Explorador para a janela. */
    private final class SoltarArquivosHandler extends TransferHandler {
        @Override
        public boolean canImport(TransferSupport support) {
            return !busy && support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
        }

        @Override
        public boolean importData(TransferSupport support) {
            if (!canImport(support)) {
                return false;
            }
            try {
                List<?> soltos = (List<?>) support.getTransferable()
                        .getTransferData(DataFlavor.javaFileListFlavor);
                List<Path> arquivos = new ArrayList<>();
                for (Object item : soltos) {
                    Path caminho = ((File) item).toPath();
                    if (Files.isDirectory(caminho)) {
                        arquivos.addAll(listarCsvs(caminho));
                    } else {
                        arquivos.add(caminho);
                    }
                }
                adicionarArquivos(arquivos);
                return true;
            } catch (UnsupportedFlavorException | IOException ex) {
                appendLog("Não foi possível adicionar os itens arrastados: " + ex.getMessage());
                return false;
            }
        }
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.forLanguageTag("pt-BR"));
        SwingUtilities.invokeLater(() -> {
            Tema.iniciar();
            javax.swing.UIManager.put("Button.arc", 10);
            javax.swing.UIManager.put("Component.arc", 10);
            javax.swing.UIManager.put("Button.margin", new Insets(6, 14, 6, 14));
            javax.swing.UIManager.put("TextField.margin", new Insets(6, 8, 6, 8));
            javax.swing.UIManager.put("ComboBox.padding", new Insets(6, 8, 6, 8));
            javax.swing.UIManager.put("ProgressBar.arc", 8);
            javax.swing.UIManager.put("ScrollPane.arc", 10);
            new MailingMergerApp().setVisible(true);
        });
    }
}
