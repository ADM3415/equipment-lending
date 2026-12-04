package org.example.equipmentlending.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.concurrent.ExecutionException;

import javax.swing.*;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.service.JdbcItemRepairService;

public class StaffItemRepairWindow {
    private static JFrame window;

    private static int readPositiveId(JTextField field, String label) {
        try {
            int id = Integer.parseInt(field.getText().trim());

            if (id <= 0) {
                throw new NumberFormatException();
            }

            return id;
        } catch (NumberFormatException failure) {
            field.requestFocusInWindow();
            field.selectAll();
            throw new IllegalArgumentException(
                    label + " must be a positive whole number.");
        }
    }

    public static void open() {
        SwingUtilities.invokeLater(() -> {
            StaffUiTheme.install();
            if (window != null && window.isDisplayable()) {
                window.setExtendedState(JFrame.NORMAL);
                window.toFront();
                window.requestFocus();
                return;
            }

            JFrame frame = new JFrame("Staff — Declare Repair");
            window = frame;
            frame.setSize(600, 350);
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

            JPanel contentPanel = new JPanel(new BorderLayout(15, 15));
            contentPanel.setBorder(
                    BorderFactory.createEmptyBorder(20, 20, 20, 20));
            frame.setContentPane(contentPanel);

            JPanel inputPanel = new JPanel(new GridLayout(2, 2, 10, 10));
            JTextField itemIdField = new JTextField();
            JTextField staffIdField = new JTextField();

            inputPanel.add(new JLabel("Item ID:"));
            inputPanel.add(itemIdField);
            inputPanel.add(new JLabel("Processing Staff ID:"));
            inputPanel.add(staffIdField);

            frame.add(inputPanel, BorderLayout.NORTH);

            JTextArea resultArea = new JTextArea(
                    "Declare an item repaired after the physical repair is complete.");
            resultArea.setEditable(false);
            resultArea.setLineWrap(true);
            resultArea.setWrapStyleWord(true);
            resultArea.setMargin(new Insets(10, 10, 10, 10));

            frame.add(new JScrollPane(resultArea), BorderLayout.CENTER);

            JButton repairButton = new JButton("Declare Repaired");
            JPanel buttonPanel = new JPanel(
                    new FlowLayout(FlowLayout.RIGHT, 0, 0));
            buttonPanel.add(repairButton);
            frame.add(buttonPanel, BorderLayout.SOUTH);

            repairButton.addActionListener(event -> {
                int itemId;
                int staffId;

                try {
                    itemId = readPositiveId(itemIdField, "Item ID");
                    staffId = readPositiveId(staffIdField, "Processing Staff ID");
                } catch (IllegalArgumentException failure) {
                    resultArea.setText(failure.getMessage());
                    return;
                }

                int choice = JOptionPane.showConfirmDialog(
                        frame,
                        "Confirm that item #" + itemId + " has been repaired?",
                        "Declare Repair",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE);

                if (choice != JOptionPane.YES_OPTION) {
                    return;
                }

                itemIdField.setEnabled(false);
                staffIdField.setEnabled(false);
                repairButton.setEnabled(false);
                resultArea.setText("Recording repair for item #" + itemId + "...");

                SwingWorker<Void, Void> worker = new SwingWorker<>() {
                    @Override
                    protected Void doInBackground() {
                        JdbcItemRepairService service =
                                new JdbcItemRepairService(new ConnectionFactory());

                        service.markAsRepaired(itemId, staffId);
                        return null;
                    }

                    @Override
                    protected void done() {
                        try {
                            get();
                            resultArea.setText(
                                    "Repair recorded for item #" + itemId
                                    + ".\nIts condition was changed to GOOD.");
                        } catch (ExecutionException failure) {
                            resultArea.setText("Could not record repair: "
                                    + failure.getCause().getMessage());
                        } catch (InterruptedException failure) {
                            Thread.currentThread().interrupt();
                            resultArea.setText(
                                    "Could not confirm the result. Check item #"
                                    + itemId + " before trying again.");
                        } finally {
                            itemIdField.setEnabled(true);
                            staffIdField.setEnabled(true);
                            repairButton.setEnabled(true);
                        }
                    }
                };

                worker.execute();
            });

            StaffUiTheme.decorateWorkflow(frame, "EQUIPMENT", "Declare a repair",
                    "Record that an item has been repaired.");
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}