package com.luminaopt.installer;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * LuminaOpt 3.0 — Clean OptiFine-Style Double-Click .jar Installer.
 * Only asks for .minecraft folder, Minecraft version, and Loader (Direct / NeoForge / Forge).
 * Original Minecraft version is strictly required; all features (Shaders, Dynamic Lights,
 * 200-Chunk LOD, OpenGL+Vulkan, OptiFine UI & compat) come built into ONE single mod.
 */
public final class LuminaInstallerApp {
    private static final Color BG_DARK = new Color(22, 24, 30);
    private static final Color BG_CARD = new Color(32, 35, 44);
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

        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--mcdir" -> { if (i + 1 < args.length) mcDir = Path.of(args[++i]); }
                case "--version" -> { if (i + 1 < args.length) mcVersion = args[++i]; }
                case "--loader" -> { if (i + 1 < args.length) loader = args[++i]; }
            }
        }

        InstallEngine engine = new InstallEngine();
        try {
            engine.install(
                    new InstallEngine.InstallOptions(mcDir, mcVersion, loader, "AUTO", "CUSTOM", 200, true),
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

        JFrame frame = new JFrame("LuminaOpt v" + InstallEngine.APP_VERSION + " — Instalador");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(540, 420);
        frame.setMinimumSize(new Dimension(500, 390));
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
        JLabel subtitle = new JLabel("Todo en un solo mod — Shaders + Dynamic Lights + 200 Chunks + OpenGL/Vulkan");
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subtitle.setForeground(TEXT_MUTED);
        header.add(title, BorderLayout.NORTH);
        header.add(subtitle, BorderLayout.SOUTH);
        root.add(header, BorderLayout.NORTH);

        // Clean OptiFine-style Form (ONLY folder, version, and loader!)
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(BG_CARD);
        form.setBorder(new EmptyBorder(14, 14, 14, 14));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(7, 6, 7, 6);
        gc.fill = GridBagConstraints.HORIZONTAL;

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

        Set<String> versionList = new LinkedHashSet<>(List.of("26.4.1", "26.4", "26.3", "26.2", "26.1.2"));
        versionList.addAll(InstallEngine.detectInstalledVanillaVersions(defaultDir));
        JComboBox<String> versionBox = new JComboBox<>(versionList.toArray(new String[0]));
        versionBox.setEditable(true);
        addRow(form, gc, 1, "Version:", versionBox, null);

        JComboBox<String> loaderBox = new JComboBox<>(new String[]{
                "Instalacion Directa (Fabric + Realms)",
                "NeoForge",
                "Forge"
        });
        addRow(form, gc, 2, "Loader:", loaderBox, null);

        JTextArea logArea = new JTextArea(5, 40);
        logArea.setEditable(false);
        logArea.setFont(new Font("Consolas", Font.PLAIN, 11));
        logArea.setBackground(new Color(14, 16, 20));
        logArea.setForeground(new Color(180, 230, 200));
        logArea.setText("Listo para instalar LuminaOpt " + InstallEngine.APP_VERSION + ".\nRequiere tener la version original instalada en el Minecraft Launcher.\n");

        JProgressBar progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setString("Listo");

        JPanel centerPanel = new JPanel(new BorderLayout(0, 10));
        centerPanel.setBackground(BG_DARK);
        centerPanel.add(form, BorderLayout.NORTH);
        centerPanel.add(new JScrollPane(logArea), BorderLayout.CENTER);
        centerPanel.add(progressBar, BorderLayout.SOUTH);
        root.add(centerPanel, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setBackground(BG_DARK);

        JButton extractBtn = new JButton("Extraer");
        JButton installBtn = new JButton("Instalar");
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
                        engine.extractOnly(target, (pct, msg) -> { setProgress(pct); publish(msg); });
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
                            JOptionPane.showMessageDialog(frame, "LuminaOpt extraido correctamente.", "LuminaOpt", JOptionPane.INFORMATION_MESSAGE);
                        } catch (Exception ex) {
                            JOptionPane.showMessageDialog(frame, "Error: " + ex.getMessage(), "LuminaOpt", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                }.execute();
            }
        });

        installBtn.addActionListener(e -> {
            if (InstallEngine.isOfficialLauncherRunning()) {
                int choice = JOptionPane.showConfirmDialog(
                        frame,
                        "El Minecraft Launcher oficial esta abierto.\n" +
                        "Cierralo primero para que no sobrescriba la nueva version al cerrarse.\n\n" +
                        "¿Ya lo cerraste y deseas continuar?",
                        "Cierra el Minecraft Launcher",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE
                );
                if (choice != JOptionPane.YES_OPTION) return;
            }

            String mcVer = String.valueOf(versionBox.getSelectedItem()).trim();
            int loaderIdx = loaderBox.getSelectedIndex();
            String loader = loaderIdx == 0 ? "fabric" : (loaderIdx == 1 ? "neoforge" : "forge");

            // Always enforce original vanilla version installed + full built-in engine!
            InstallEngine.InstallOptions opts = new InstallEngine.InstallOptions(
                    Path.of(dirField.getText().trim()), mcVer, loader, "AUTO", "CUSTOM", 200, true
            );

            installBtn.setEnabled(false);
            extractBtn.setEnabled(false);
            logArea.setText("");
            progressBar.setValue(0);

            new SwingWorker<Void, String>() {
                @Override
                protected Void doInBackground() throws Exception {
                    engine.install(opts, (pct, msg) -> { setProgress(pct); publish(msg); });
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
                                "LuminaOpt " + InstallEngine.APP_VERSION + " instalado correctamente.\nAbre tu Minecraft Launcher y elige el perfil LuminaOpt " + mcVer + ".",
                                "Instalacion Exitosa",
                                JOptionPane.INFORMATION_MESSAGE
                        );
                    } catch (Exception ex) {
                        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                        logArea.append("ERROR: " + cause.getMessage() + "\n");
                        JOptionPane.showMessageDialog(frame, cause.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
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
