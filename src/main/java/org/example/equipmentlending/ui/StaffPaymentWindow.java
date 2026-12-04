package org.example.equipmentlending.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.concurrent.ExecutionException;

import javax.swing.*;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Payment;
import org.example.equipmentlending.service.JdbcPaymentService;

public class StaffPaymentWindow {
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

            JFrame frame = new JFrame("Staff — Record Payment");
            window = frame;
            frame.setSize(650, 450);
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

            JPanel contentPanel = new JPanel(new BorderLayout(15, 15));
            contentPanel.setBorder(
                    BorderFactory.createEmptyBorder(20, 20, 20, 20));
            frame.setContentPane(contentPanel);

            JPanel inputPanel = new JPanel(new GridLayout(5, 2, 10, 10));

            JTextField chargeIdField = new JTextField();
            JTextField amountField = new JTextField();
            JTextField paymentDateField =
                    new JTextField(LocalDate.now().toString());
            JTextField receiptField = new JTextField();
            JTextField staffIdField = new JTextField();

            inputPanel.add(new JLabel("Charge ID:"));
            inputPanel.add(chargeIdField);
            inputPanel.add(new JLabel("Amount (MAD, e.g. 5.00):"));
            inputPanel.add(amountField);
            inputPanel.add(new JLabel("Payment Date (YYYY-MM-DD):"));
            inputPanel.add(paymentDateField);
            inputPanel.add(new JLabel("Receipt Reference:"));
            inputPanel.add(receiptField);
            inputPanel.add(new JLabel("Processing Staff ID:"));
            inputPanel.add(staffIdField);

            frame.add(inputPanel, BorderLayout.NORTH);

            JTextArea resultArea = new JTextArea(
                    "Record a payment already received outside the application.");
            resultArea.setEditable(false);
            resultArea.setLineWrap(true);
            resultArea.setWrapStyleWord(true);
            resultArea.setMargin(new Insets(10, 10, 10, 10));

            frame.add(new JScrollPane(resultArea), BorderLayout.CENTER);

            JButton recordButton = new JButton("Record Payment");
            JPanel buttonPanel = new JPanel(
                    new FlowLayout(FlowLayout.RIGHT, 0, 0));
            buttonPanel.add(recordButton);
            frame.add(buttonPanel, BorderLayout.SOUTH);

            recordButton.addActionListener(event -> {
                int chargeId;
                int staffId;
                BigDecimal amount;
                LocalDate paymentDate;

                try {
                    chargeId = readPositiveId(chargeIdField, "Charge ID");
                    staffId = readPositiveId(staffIdField, "Processing Staff ID");
                } catch (IllegalArgumentException failure) {
                    resultArea.setText(failure.getMessage());
                    return;
                }

                String amountText = amountField.getText().trim();

                // Accept ordinary decimal notation, using a dot.
                if (!amountText.matches("[0-9]+(?:\\.[0-9]+)?")) {
                    resultArea.setText("Enter an amount such as 5.00, using a dot.");
                    amountField.requestFocusInWindow();
                    amountField.selectAll();
                    return;
                }

                amount = new BigDecimal(amountText);

                if (amount.signum() <= 0) {
                    resultArea.setText("Amount must be positive.");
                    return;
                }

                // The Payment model also enforces monetary limits and precision.
                if (amount.stripTrailingZeros().scale() > 2) {
                    resultArea.setText("Amount cannot contain fractional centimes.");
                    return;
                }

                if (amount.compareTo(new BigDecimal("9999999999.99")) > 0) {
                    resultArea.setText("Amount cannot exceed 9,999,999,999.99 MAD.");
                    return;
                }

                try {
                    paymentDate = LocalDate.parse(
                            paymentDateField.getText().trim());
                } catch (DateTimeParseException failure) {
                    resultArea.setText("Enter a valid date in YYYY-MM-DD format.");
                    paymentDateField.requestFocusInWindow();
                    paymentDateField.selectAll();
                    return;
                }

                String receiptReference = receiptField.getText().trim();

                if (receiptReference.isBlank()) {
                    resultArea.setText("Provide the receipt reference.");
                    receiptField.requestFocusInWindow();
                    return;
                }

                int choice = JOptionPane.showConfirmDialog(
                        frame,
                        "Record " + amount.toPlainString()
                                + " MAD against charge #" + chargeId + "?\n"
                                + "Receipt: " + receiptReference,
                        "Confirm Payment Recording",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE);

                if (choice != JOptionPane.YES_OPTION) {
                    return;
                }

                JComponent[] controls = {
                    chargeIdField, amountField, paymentDateField,
                    receiptField, staffIdField, recordButton
                };

                for (JComponent control : controls) {
                    control.setEnabled(false);
                }

                resultArea.setText("Recording payment...");

                SwingWorker<Payment, Void> worker = new SwingWorker<>() {
                    @Override
                    protected Payment doInBackground() {
                        JdbcPaymentService service =
                                new JdbcPaymentService(new ConnectionFactory());

                        return service.recordPayment(
                                chargeId, amount, paymentDate,
                                receiptReference, staffId);
                    }

                    @Override
                    protected void done() {
                        try {
                            Payment payment = get();

                            resultArea.setText(
                                    "Payment #" + payment.getId() + " recorded."
                                    + "\nCharge ID: " + chargeId
                                    + "\nAmount: "
                                    + payment.getAmount().toPlainString() + " MAD"
                                    + "\nPayment date: " + payment.getPaymentDate()
                                    + "\nReceipt: " + payment.getReceiptReference());

                            // Reduce accidental repeat submission.
                            amountField.setText("");
                            receiptField.setText("");
                        } catch (ExecutionException failure) {
                            resultArea.setText("Could not record payment: "
                                    + failure.getCause().getMessage()
                                    + "\nIf the outcome is unclear, check payment "
                                    + "history before submitting again.");
                        } catch (InterruptedException failure) {
                            Thread.currentThread().interrupt();
                            resultArea.setText(
                                    "Could not confirm the result. Check payment "
                                    + "history before submitting again.");
                        } finally {
                            for (JComponent control : controls) {
                                control.setEnabled(true);
                            }
                        }
                    }
                };

                worker.execute();
            });

            StaffUiTheme.decorateWorkflow(frame, "FINANCE", "Record a payment",
                    "Record a payment received outside the application.");
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}