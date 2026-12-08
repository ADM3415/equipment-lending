package org.example.equipmentlending.ui;

import org.example.equipmentlending.repository.EquipmentQrRepository.EquipmentLabel;
import org.example.equipmentlending.service.EquipmentQrService;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.imageio.ImageIO;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.print.*;
import java.nio.file.*;
import java.io.OutputStream;
import java.util.Locale;

public final class EquipmentQrDialog {

    private EquipmentQrDialog() {}

    public static void show(
        Component parent,
        EquipmentLabel equipment,
        BufferedImage qr
    ) {

        Window owner = SwingUtilities.getWindowAncestor(parent);

        JDialog dialog = new JDialog(
            owner,
            "Equipment QR identity",
            Dialog.ModalityType.APPLICATION_MODAL
        );

        dialog.setDefaultCloseOperation(
            WindowConstants.DISPOSE_ON_CLOSE
        );

        JPanel content = new JPanel(new BorderLayout(0, 12));

        content.setBorder(
            BorderFactory.createEmptyBorder(18, 20, 18, 20)
        );

        JPanel label = new JPanel(new BorderLayout(0, 8));

        label.setBackground(Color.WHITE);
        label.setBorder(
            BorderFactory.createEmptyBorder(14, 14, 14, 14)
        );

        JLabel heading = new JLabel(
            "EQUIPMENT LENDING", SwingConstants.CENTER
        );

        heading.setForeground(new Color(20, 40, 61));
        heading.setFont(
            heading.getFont().deriveFont(Font.BOLD, 12f)
        );

        JLabel code = new JLabel(
            new ImageIcon(qr), SwingConstants.CENTER
        );

        JPanel details = new JPanel();
        details.setOpaque(false);
        details.setLayout(
            new BoxLayout(details, BoxLayout.Y_AXIS)
        );

        JLabel identifier = new JLabel(equipment.displayId());
        identifier.setForeground(new Color(20, 40, 61));
        identifier.setFont(
            identifier.getFont().deriveFont(Font.BOLD, 22f)
        );
        identifier.setAlignmentX(Component.CENTER_ALIGNMENT);

        JTextArea name = new JTextArea(equipment.name());
        name.setEditable(false);
        name.setOpaque(false);
        name.setForeground(Color.DARK_GRAY);
        name.setLineWrap(true);
        name.setWrapStyleWord(true);
        name.setColumns(24);
        name.setRows(2);
        name.setFont(name.getFont().deriveFont(14f));

        JLabel type = new JLabel(equipment.type());
        type.setForeground(Color.DARK_GRAY);
        type.setAlignmentX(Component.CENTER_ALIGNMENT);

        details.add(identifier);
        details.add(Box.createVerticalStrut(5));
        details.add(name);
        details.add(type);

        label.add(heading, BorderLayout.NORTH);
        label.add(code, BorderLayout.CENTER);
        label.add(details, BorderLayout.SOUTH);

        JPanel bottom = new JPanel(new BorderLayout(0, 8));

        JLabel info = new JLabel(
            "Permanent identity - safe to reprint.",
            SwingConstants.CENTER
        );

        JPanel actions = new JPanel(
            new FlowLayout(FlowLayout.CENTER)
        );

        JButton save = new JButton("Save PNG");
        JButton print = new JButton("Print label");
        JButton close = new JButton("Close");

        save.addActionListener(e -> save(dialog, equipment));
        print.addActionListener(e -> print(dialog, equipment, qr));
        close.addActionListener(e -> dialog.dispose());

        actions.add(save);
        actions.add(print);
        actions.add(close);

        bottom.add(info, BorderLayout.NORTH);
        bottom.add(actions, BorderLayout.SOUTH);

        content.add(label, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);

        dialog.setContentPane(content);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private static void save(
        Component parent,
        EquipmentLabel equipment
    ) {

        JFileChooser chooser = new JFileChooser();

        chooser.setFileFilter(
            new FileNameExtensionFilter("PNG image", "png")
        );

        chooser.setSelectedFile(
            new java.io.File(equipment.displayId() + ".png")
        );

        if (chooser.showSaveDialog(parent) !=
            JFileChooser.APPROVE_OPTION) {
            return;
        }

        Path path = chooser.getSelectedFile().toPath();

        if (!path.toString()
            .toLowerCase(Locale.ROOT).endsWith(".png")) {

            path = Path.of(path + ".png");
        }

        try {
            BufferedImage image = EquipmentQrService.generate(
                equipment.token(), 1024
            );

            try (OutputStream output = Files.newOutputStream(
                path, StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE
            )) {
                if (!ImageIO.write(image, "PNG", output)) {
                    throw new java.io.IOException(
                        "PNG encoder unavailable."
                    );
                }
            }

            JOptionPane.showMessageDialog(
                parent, "QR code saved successfully."
            );

        } catch (Exception ex) {

            JOptionPane.showMessageDialog(
                parent,
                "Unable to save QR code. Choose a new writable filename.",
                "Export failed",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private static void print(
        Component parent,
        EquipmentLabel equipment,
        BufferedImage qr
    ) {

        PrinterJob job = PrinterJob.getPrinterJob();

        job.setJobName(
            "Equipment label " + equipment.displayId()
        );

        job.setPrintable((graphics, page, index) -> {

            if (index != 0) {
                return Printable.NO_SUCH_PAGE;
            }

            Graphics2D g = (Graphics2D) graphics.create();

            try {
                g.translate(
                    page.getImageableX(),
                    page.getImageableY()
                );

                double scale = Math.min(
                    1.0,
                    Math.min(
                        page.getImageableWidth() / 220.0,
                        page.getImageableHeight() / 220.0
                    )
                );

                g.scale(scale, scale);

                g.setColor(Color.WHITE);
                g.fillRect(0, 0, 220, 220);

                g.setColor(Color.BLACK);
                g.drawRect(1, 1, 218, 218);

                g.setFont(new Font(
                    Font.SANS_SERIF, Font.BOLD, 10
                ));

                centered(g, "EQUIPMENT LENDING", 110, 18);

                g.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                );

                g.drawImage(qr, 45, 25, 130, 130, null);

                g.setFont(new Font(
                    Font.SANS_SERIF, Font.BOLD, 16
                ));

                centered(g, equipment.displayId(), 110, 174);

                g.setFont(new Font(
                    Font.SANS_SERIF, Font.PLAIN, 10
                ));

                centered(
                    g,
                    fit(g, equipment.name(), 200),
                    110, 191
                );

                centered(g, equipment.type(), 110, 207);

                return Printable.PAGE_EXISTS;

            } finally {
                g.dispose();
            }
        });

        if (!job.printDialog()) {
            return;
        }

        new SwingWorker<Void, Void>() {

            protected Void doInBackground() throws Exception {
                job.print();
                return null;
            }

            protected void done() {
                try {
                    get();

                    JOptionPane.showMessageDialog(
                        parent, "Label submitted to printer."
                    );

                } catch (Exception ex) {

                    JOptionPane.showMessageDialog(
                        parent, "Printing failed.",
                        "Print error", JOptionPane.ERROR_MESSAGE
                    );
                }
            }
        }.execute();
    }

    private static void centered(
        Graphics2D g, String text, int x, int y
    ) {
        g.drawString(
            text,
            x - g.getFontMetrics().stringWidth(text) / 2,
            y
        );
    }

    private static String fit(
        Graphics2D g, String text, int width
    ) {

        if (g.getFontMetrics().stringWidth(text) <= width) {
            return text;
        }

        while (!text.isEmpty() &&
            g.getFontMetrics().stringWidth(text + "...") > width) {

            text = text.substring(0, text.length() - 1);
        }

        return text + "...";
    }
}