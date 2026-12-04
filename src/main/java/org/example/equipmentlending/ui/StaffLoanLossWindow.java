package org.example.equipmentlending.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.concurrent.ExecutionException;

import javax.swing.*;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Loan;
import org.example.equipmentlending.service.JdbcLoanLossService;

public class StaffLoanLossWindow {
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

            JFrame frame = new JFrame("Staff — Report Loss");
            window = frame;
            frame.setSize(650, 450);
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

            JPanel contentPanel = new JPanel(new BorderLayout(15, 15));
            contentPanel.setBorder(
                    BorderFactory.createEmptyBorder(20, 20, 20, 20));
            frame.setContentPane(contentPanel);

            JPanel inputPanel = new JPanel(new GridLayout(4, 2, 10, 10));

            JTextField loanIdField = new JTextField();
            JTextField staffIdField = new JTextField();
            JTextField reportDateField =
                    new JTextField(LocalDate.now().toString());
            JTextField descriptionField = new JTextField();

            inputPanel.add(new JLabel("Loan ID:"));
            inputPanel.add(loanIdField);
            inputPanel.add(new JLabel("Processing Staff ID:"));
            inputPanel.add(staffIdField);
            inputPanel.add(new JLabel("Loss-report Date (YYYY-MM-DD):"));
            inputPanel.add(reportDateField);
            inputPanel.add(new JLabel("Description:"));
            inputPanel.add(descriptionField);

            frame.add(inputPanel, BorderLayout.NORTH);

            JTextArea resultArea = new JTextArea(
                    "Enter the loss-report information. A description is required.");
            resultArea.setEditable(false);
            resultArea.setLineWrap(true);
            resultArea.setWrapStyleWord(true);
            resultArea.setMargin(new Insets(10, 10, 10, 10));

            frame.add(new JScrollPane(resultArea), BorderLayout.CENTER);

            JButton reportButton = new JButton("Report Loss");
            JPanel buttonPanel = new JPanel(
                    new FlowLayout(FlowLayout.RIGHT, 0, 0));
            buttonPanel.add(reportButton);
            frame.add(buttonPanel, BorderLayout.SOUTH);

            reportButton.addActionListener(event -> {
                int loanId;
                int staffId;
                LocalDate reportDate;

                try {
                    loanId = readPositiveId(loanIdField, "Loan ID");
                    staffId = readPositiveId(staffIdField, "Processing Staff ID");
                } catch (IllegalArgumentException failure) {
                    resultArea.setText(failure.getMessage());
                    return;
                }

                try {
                    reportDate = LocalDate.parse(reportDateField.getText().trim());
                } catch (DateTimeParseException failure) {
                    resultArea.setText("Enter a valid date in YYYY-MM-DD format.");
                    reportDateField.requestFocusInWindow();
                    reportDateField.selectAll();
                    return;
                }

                String description = descriptionField.getText().trim();

                if (description.isBlank()) {
                    resultArea.setText("Provide a description of the loss.");
                    descriptionField.requestFocusInWindow();
                    return;
                }

                int choice = JOptionPane.showConfirmDialog(
                        frame,
                        "Report the item on loan #" + loanId + " as lost?\n"
                        + "This closes the loan. Applicable late fees may be recorded.",
                        "Confirm Loss Report",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE);

                if (choice != JOptionPane.YES_OPTION) {
                    return;
                }

                JComponent[] controls = {
                    loanIdField, staffIdField, reportDateField,
                    descriptionField, reportButton
                };

                for (JComponent control : controls) {
                    control.setEnabled(false);
                }

                resultArea.setText("Recording loss for loan #" + loanId + "...");

                SwingWorker<Loan, Void> worker = new SwingWorker<>() {
                    @Override
                    protected Loan doInBackground() {
                        JdbcLoanLossService service =
                                new JdbcLoanLossService(new ConnectionFactory());

                        return service.reportLoss(
                                loanId, staffId, reportDate, description);
                    }

                    @Override
                    protected void done() {
                        try {
                            Loan loan = get();

                            resultArea.setText(
                                    "Loss recorded for loan #" + loan.getId()
                                    + "\nLoan status: " + loan.getStatus()
                                    + "\nItem ID: " + loan.getItem().getId()
                                    + "\nItem status: " + loan.getItem().getStatus()
                                    + "\nSubmitted report date: " + reportDate
                                    + "\nSubmitted description: " + description);

                            resultArea.setCaretPosition(0);
                        } catch (ExecutionException failure) {
                            resultArea.setText("Could not report loss: "
                                    + failure.getCause().getMessage());
                        } catch (InterruptedException failure) {
                            Thread.currentThread().interrupt();
                            resultArea.setText(
                                    "Could not confirm the result. Check loan #"
                                    + loanId + " before trying again.");
                        } finally {
                            for (JComponent control : controls) {
                                control.setEnabled(true);
                            }
                        }
                    }
                };

                worker.execute();
            });

            StaffUiTheme.decorateWorkflow(frame, "EQUIPMENT", "Report a loss",
                    "Identify the loan and provide a description of the loss.");
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}