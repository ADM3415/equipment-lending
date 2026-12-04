package org.example.equipmentlending.ui;

import javax.swing.*;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Loan;
import org.example.equipmentlending.service.JdbcLoanRegistrationService;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.concurrent.ExecutionException;

public class StaffLoanRegistrationWindow {


    public static JPanel createPanel() {
        JPanel contentPanel = new JPanel(new BorderLayout(15, 15));
        contentPanel.setBorder(
                BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel inputPanel = new JPanel(
                new GridLayout(5, 2, 10, 10));

        JTextField loanIdField = new JTextField();
        JTextField studentIdField = new JTextField();
        JTextField itemIdField = new JTextField();
        JTextField staffIdField = new JTextField();

        JTextField borrowDateField = new JTextField(
                LocalDate.now().toString());

        inputPanel.add(new JLabel("Loan ID:"));
        inputPanel.add(loanIdField);

        inputPanel.add(new JLabel("Student ID:"));
        inputPanel.add(studentIdField);

        inputPanel.add(new JLabel("Item ID:"));
        inputPanel.add(itemIdField);

        inputPanel.add(new JLabel("Registering Staff ID:"));
        inputPanel.add(staffIdField);

        inputPanel.add(new JLabel("Borrowing Date (YYYY-MM-DD):"));
        inputPanel.add(borrowDateField);

        contentPanel.add(inputPanel, BorderLayout.NORTH);

        JTextArea resultArea = new JTextArea();
        resultArea.setMargin(new java.awt.Insets(10, 10, 10, 10));
        resultArea.setEditable(false);
        resultArea.setLineWrap(true);
        resultArea.setWrapStyleWord(true);
        StaffUiTheme.feedback(resultArea, StaffUiTheme.Feedback.INFO, "Enter the loan information.");

        contentPanel.add(
                new JScrollPane(resultArea),
                BorderLayout.CENTER);

        JButton registerButton = new JButton("Register Loan");

        registerButton.addActionListener(event -> {
            int loanId;
            int studentId;
            int itemId;
            int staffId;
            LocalDate borrowDate;

            try {
                loanId = Integer.parseInt(loanIdField.getText().trim());
                studentId = Integer.parseInt(studentIdField.getText().trim());
                itemId = Integer.parseInt(itemIdField.getText().trim());
                staffId = Integer.parseInt(staffIdField.getText().trim());

                if (loanId <= 0 || studentId <= 0
                        || itemId <= 0 || staffId <= 0) {
                    throw new NumberFormatException();
                }

            } catch (NumberFormatException failure) {
                StaffUiTheme.feedback(resultArea, StaffUiTheme.Feedback.ERROR, "All IDs must be positive whole numbers.");
                return;
            }

            try {
                borrowDate = LocalDate.parse(
                        borrowDateField.getText().trim());
            } catch (DateTimeParseException failure) {
                StaffUiTheme.feedback(resultArea, StaffUiTheme.Feedback.ERROR, "Enter a valid date in YYYY-MM-DD format.");
                return;
            }

            JTextField[] fields = {
                    loanIdField, studentIdField, itemIdField, staffIdField, borrowDateField
            };

            registerButton.setEnabled(false);
            for (JTextField field : fields) {
                field.setEnabled(false);
            }
            StaffUiTheme.feedback(resultArea, StaffUiTheme.Feedback.BUSY, "Registering loan #" + loanId + "...");

            SwingWorker<Loan, Void> worker = new SwingWorker<>() {
                @Override
                protected Loan doInBackground() {
                    JdbcLoanRegistrationService service = new JdbcLoanRegistrationService(new ConnectionFactory());

                    return service.registerLoan(loanId, studentId, itemId, staffId, borrowDate);
                }

                @Override
                protected void done() {
                    try {
                        Loan loan = get();
                        StaffUiTheme.feedback(resultArea, StaffUiTheme.Feedback.SUCCESS, 
                                "Registered loan #" + loan.getId()
                                        + "\nStudent ID: " + loan.getStudent().getId()
                                        + "\nItem ID: " + loan.getItem().getId()
                                        + "\nRegistering staff ID: " + staffId
                                        + "\nBorrowing date: " + borrowDate
                                        + "\nDue date: " + loan.getDueDate()
                                        + "\nStatus: " + loan.getStatus());
                    } catch (ExecutionException failure) {
                        StaffUiTheme.feedback(resultArea, StaffUiTheme.Feedback.ERROR, "Could not register loan: "
                                + failure.getCause().getMessage());
                    } catch (InterruptedException failure) {
                        Thread.currentThread().interrupt();
                        StaffUiTheme.feedback(resultArea, StaffUiTheme.Feedback.WARNING, "Could not confirm the result. Check loan #"
                                + loanId + " before trying again.");
                    } finally {
                        for (JTextField field : fields) {
                            field.setEnabled(true);
                        }
                        registerButton.setEnabled(true);
                    }
                }
            };

            worker.execute();
        });

        JPanel buttonPanel = new JPanel(
                new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 0, 0));
        buttonPanel.add(registerButton);
        contentPanel.add(buttonPanel, BorderLayout.SOUTH);

        return StaffUiTheme.decorateWorkflow(contentPanel, registerButton, "LOANS", "Register a loan",
                "Enter the member, item, staff and borrowing date.");
    }
}