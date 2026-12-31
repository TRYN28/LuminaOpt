package com.luminaopt.installer;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * LuminaOpt Double-Click .jar Installer (OptiFine-style UX) + CLI Mode.
 */
public final class LuminaInstallerApp {
    private static final Color BG_DARK = new Color(20, 22, 28);
    private static final Color BG_CARD = new Color(30, 33, 42);
    private static final Color ACCENT = new Color(56, 189, 248);
    private static final Color TEXT_MAIN = new Color(238, 242, 248);
    private static final Color TEXT_MUTED = new Color(156, 166, 184);

    public static void main(String[] args) {
        if (args.length > 0 && "--cli".equalsIgnoreCase(args[0])) {
            runCli(args);
            return;
        }
        SwingUtilities.invokeLater(LuminaInstallerApp::launchGui);
    }

    private static void runCli(String[] args) {
        Path mcDir = InstallEngine.detectMinecraftDir();
        String mcVersion = "26.4.1";
        String loader = "fabric";
        String backend = "opengl";
        String preset = "IGPU_TURBO";
        boolean lod200 = true;
        boolean requireVanilla = true;

        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--mcdir" -> { if (i + 1 < args.length) mcDir = Path.of(args[++i]); }
                case "--version" -> { if (i + 1 < args.length) mcVersion = args[++i]; }
                case "--loader" -> { if (i + 1 < args.length) loader = args[++i]; }
                case "--backend" -> { if (i + 1 < args.length) backend = args[++i]; }
                case "--preset" -> { if (i + 1 < args.length) preset = args[++i]; }
                case "--no-lod" -> lod200 = false;
                case "--skip-vanilla-check" -> requireVanilla = false;
            }
        }

        InstallEngine engine = new InstallEngine();
        try {
            engine.install(
                    new InstallEngine.InstallOptions(mcDir, mcVersion, loader, backend, preset, lod200, requireVanilla),
                    (pct, msg) -> System.out.printf("[%3d%%] %s%n", pct, msg)
            );
            System.exit(0);
        } catch (Exception e) {
            System.err.println("ERROR: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void launchGui() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        JFrame frame = new JFrame("LuminaOpt v" + InstallEngine.APP_VERSION + " - Instalador de Optimizacion");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(620, 580);
        frame.setMinimumSize(new Dimension(580, 540));
        frame.setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(BG_DARK);
        root.setBorder(new EmptyBorder(18, 22, 18, 22));

        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(BG_DARK);
        JLabel title = new JLabel("LuminaOpt " + InstallEngine.APP_VERSION);
        title.setFont(new Font("Segoe UI", Font.BOLD, 24));
        title.setForeground(ACCENT);
        JLabel subtitle = new JLabel("Optimizacion Cliente + Shaders Propios + 200 Chunks LOD + Realms Compatible");
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subtitle.setForeground(TEXT_MUTED);
        header.add(title, BorderLayout.NORTH);
        header.add(subtitle, BorderLayout.SOUTH);
        root.add(header, BorderLayout.NORTH);

        // Form Card
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(BG_CARD);
        form.setBorder(new EmptyBorder(16, 16, 16, 16));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 6, 6, 6);
        gc.fill = GridBagConstraints.HORIZONTAL;

        // 1. .minecraft Folder
        Path defaultDir = InstallEngine.detectMinecraftDir();
        JTextField dirField = new JTextField(defaultDir.toString());
        JButton browseBtn = new JButton("Explorar...");
        browseBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser(dirField.getText());
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
                dirField.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        });
        addRow(form, gc, 0, "Carpeta .minecraft:", dirField, browseBtn);

        // 2. Minecraft Version
        Set<String> versionList = new LinkedHashSet<>(List.of(
                "26.4.1", "26.4", "26.3", "26.2", "26.1.2", "1.21.4", "1.21.1", "1.20.1"
        ));
        versionList.addAll(InstallEngine.detectInstalledVanillaVersions(defaultDir));
        JComboBox<String> versionBox = new JComboBox<>(versionList.toArray(new String[0]));
        versionBox.setEditable(true);
        addRow(form, gc, 1, "Version de Minecraft:", versionBox, null);

        // 3. Mod Loader
        JComboBox<String> loaderBox = new JComboBox<>(new String[]{
                "Fabric (Recomendado - Perfil Directo + Realms)",
                "NeoForge",
                "Forge"
        });
        addRow(form, gc, 2, "Mod Loader:", loaderBox, null);

        // 4. Graphics Backend (OpenGL vs Vulkan)
        JComboBox<String> backendBox = new JComboBox<>(new String[]{
                "OpenGL + Shaders (Sodium + Iris + LuminaShader + 200 Chunks)",
                "Vulkan (VulkanMod - Sin shaders GLSL)"
        });
        addRow(form, gc, 3, "Motor Grafico:", backendBox, null);

        // 5. Hardware Preset
        JComboBox<String> presetBox = new JComboBox<>(new String[]{
                "PC sin GPU dedicada (iGPU Turbo / Max FPS)",
                "Equilibrado (Calidad + FPS)",
                "PC con GPU dedicada (Ultra Pseudo-RT)"
        });
        addRow(form, gc, 4, "Perfil de Hardware:", presetBox, null);

        // 6. Checkboxes
        JCheckBox lodCheck = new JCheckBox("Activar 200 Chunks LOD (Distant Horizons)", true);
        lodCheck.setBackground(BG_CARD);
        lodCheck.setForeground(TEXT_MAIN);
        JCheckBox vanillaCheck = new JCheckBox("Requerir version original instalada (como OptiFine)", true);
        vanillaCheck.setBackground(BG_CARD);
        vanillaCheck.setForeground(TEXT_MAIN);

        gc.gridx = 0; gc.gridy = 5; gc.gridwidth = 3;
        form.add(lodCheck, gc);
        gc.gridy = 6;
        form.add(vanillaCheck, gc);

        // Log area + progress bar
        JTextArea logArea = new JTextArea(6, 40);
        logArea.setEditable(false);
        logArea.setFont(new Font("Consolas", Font.PLAIN, 11));
        logArea.setBackground(new Color(14, 16, 20));
        logArea.setForeground(new Color(180, 230, 200));
        logArea.setText("Listo para instalar LuminaOpt.\nSe detecto automaticamente tu carpeta .minecraft.\n");

        JProgressBar progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setString("Listo");

        JPanel centerPanel = new JPanel(new BorderLayout(0, 10));
        centerPanel.setBackground(BG_DARK);
        centerPanel.add(form, BorderLayout.NORTH);
        centerPanel.add(new JScrollPane(logArea), BorderLayout.CENTER);
        centerPanel.add(progressBar, BorderLayout.SOUTH);
        root.add(centerPanel, BorderLayout.CENTER);

        // Action Buttons
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setBackground(BG_DARK);

        JButton extractBtn = new JButton("Extraer Mod / Shader");
        JButton installBtn = new JButton("Instalar LuminaOpt");
        installBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));

        InstallEngine engine = new InstallEngine();

        extractBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser(dirField.getText());
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
                Path target = chooser.getSelectedFile().toPath();
                installBtn.setEnabled(false);
                extractBtn.setEnabled(false);
                new SwingWorker<Void, String>() {
                    @Override
                    protected Void doInBackground() throws Exception {
                        engine.extractOnly(target, (pct, msg) -> {
                            setProgress(pct);
                            publish(msg);
                        });
                        return null;
                    }
                    @Override
                    protected void process(List<String> chunks) {
                        for (String m : chunks) logArea.append(m + "\n");
                        progressBar.setValue(getProgress());
                        progressBar.setString(getProgress() + "%");
                    }
                    @Override
                    protected void done() {
                        installBtn.setEnabled(true);
                        extractBtn.setEnabled(true);
                        try {
                            get();
                            JOptionPane.showMessageDialog(frame, "Mod y LuminaShader extraidos correctamente.", "LuminaOpt", JOptionPane.INFORMATION_MESSAGE);
                        } catch (Exception ex) {
                            JOptionPane.showMessageDialog(frame, "Error: " + ex.getMessage(), "LuminaOpt", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                }.execute();
            }
        });

        installBtn.addActionListener(e -> {
            String mcVer = String.valueOf(versionBox.getSelectedItem()).trim();
            int loaderIdx = loaderBox.getSelectedIndex();
            String loader = loaderIdx == 0 ? "fabric" : (loaderIdx == 1 ? "neoforge" : "forge");
            String backend = backendBox.getSelectedIndex() == 0 ? "opengl" : "vulkan";
            int pIdx = presetBox.getSelectedIndex();
            String preset = pIdx == 0 ? "IGPU_TURBO" : (pIdx == 1 ? "BALANCED" : "ULTRA_RT");

            InstallEngine.InstallOptions opts = new InstallEngine.InstallOptions(
                    Path.of(dirField.getText().trim()),
                    mcVer,
                    loader,
                    backend,
                    preset,
                    lodCheck.isSelected(),
                    vanillaCheck.isSelected()
            );

            installBtn.setEnabled(false);
            extractBtn.setEnabled(false);
            logArea.setText("");
            progressBar.setValue(0);

            new SwingWorker<Void, String>() {
                @Override
                protected Void doInBackground() throws Exception {
                    engine.install(opts, (pct, msg) -> {
                        setProgress(pct);
                        publish(msg);
                    });
                    return null;
                }
                @Override
                protected void process(List<String> chunks) {
                    for (String m : chunks) logArea.append(m + "\n");
                    progressBar.setValue(getProgress());
                    progressBar.setString(getProgress() + "%");
                }
                @Override
                protected void done() {
                    installBtn.setEnabled(true);
                    extractBtn.setEnabled(true);
                    try {
                        get();
                        JOptionPane.showMessageDialog(
                                frame,
                                "LuminaOpt se instalo correctamente!\nAbre tu Minecraft Launcher y selecciona 'LuminaOpt " + mcVer + "'.",
                                "Instalacion Exitosa",
                                JOptionPane.INFORMATION_MESSAGE
                        );
                    } catch (Exception ex) {
                        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                        logArea.append("ERROR: " + cause.getMessage() + "\n");
                        JOptionPane.showMessageDialog(frame, cause.getMessage(), "Error de Instalacion", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });

        footer.add(extractBtn);
        footer.add(installBtn);
        root.add(footer, BorderLayout.SOUTH);

        frame.setContentPane(root);
        frame.setVisible(true);
    }

    private static void addRow(JPanel panel, GridBagConstraints gc, int row, String labelText, JComponent field, JComponent extra) {
        gc.gridy = row;
        gc.gridwidth = 1;
        gc.gridx = 0;
        gc.weightx = 0.0;
        JLabel lbl = new JLabel(labelText);
        lbl.setForeground(TEXT_MAIN);
        lbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        panel.add(lbl, gc);

        gc.gridx = 1;
        gc.weightx = 1.0;
        gc.gridwidth = (extra == null) ? 2 : 1;
        panel.add(field, gc);

        if (extra != null) {
            gc.gridx = 2;
            gc.weightx = 0.0;
            gc.gridwidth = 1;
            panel.add(extra, gc);
        }
    }
}
