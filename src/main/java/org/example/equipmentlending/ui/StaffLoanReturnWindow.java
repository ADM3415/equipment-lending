package org.example.equipmentlending.ui;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import javax.swing.*;

import java.util.concurrent.ExecutionException;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Loan;
import org.example.equipmentlending.service.JdbcLoanReturnService;
import org.example.equipmentlending.model.ItemCondition;
import org.example.equipmentlending.model.MemberType;

public class StaffLoanReturnWindow {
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

            window = new JFrame("Staff — Return Equipment");
            window.setSize(650, 500);
            window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            JPanel contentPanel = new JPanel(new BorderLayout(15, 15));
            contentPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
            window.setContentPane(contentPanel);

            JPanel inputPanel = new JPanel(new GridLayout(7, 2, 10, 10));

            JTextField loanIdField = new JTextField();
            JComboBox<MemberType> returnerTypeBox = new JComboBox<>(MemberType.values());
            JTextField returnerIdField = new JTextField();
            JTextField staffIdField = new JTextField();
            JTextField returnDateField = new JTextField(LocalDate.now().toString());
            JComboBox<ItemCondition> conditionBox = new JComboBox<>(ItemCondition.values());
            JTextField descriptionField = new JTextField();

            inputPanel.add(new JLabel("Loan ID:"));
            inputPanel.add(loanIdField);

            inputPanel.add(new JLabel("Returner type:"));
            inputPanel.add(returnerTypeBox);

            inputPanel.add(new JLabel("Returner ID:"));
            inputPanel.add(returnerIdField);

            inputPanel.add(new JLabel("Processing Staff ID:"));
            inputPanel.add(staffIdField);

            inputPanel.add(new JLabel("Return Date (YYYY-MM-DD):"));
            inputPanel.add(returnDateField);

            inputPanel.add(new JLabel("Return condition:"));
            inputPanel.add(conditionBox);

            inputPanel.add(new JLabel("Description:"));
            inputPanel.add(descriptionField);

            window.add(inputPanel, BorderLayout.NORTH);

            JTextArea resultArea = new JTextArea(
                    "Enter the return information. "
                            + "A description is required for damaged equipment.");
            resultArea.setMargin(new java.awt.Insets(10, 10, 10, 10));
            resultArea.setEditable(false);
            resultArea.setLineWrap(true);
            resultArea.setWrapStyleWord(true);

            window.add(new JScrollPane(resultArea), BorderLayout.CENTER);

            JButton returnButton = new JButton("Record Return");
            returnButton.addActionListener(event -> {
                int loanId;
                int returnerId;
                int staffId;
                LocalDate returnDate;

                try {
                    loanId = readPositiveId(loanIdField, "Loan ID");
                    returnerId = readPositiveId(returnerIdField, "Returner ID");
                    staffId = readPositiveId(staffIdField, "Processing Staff ID");
                } catch (IllegalArgumentException failure) {
                    resultArea.setText(failure.getMessage());
                    return;
                }

                try {
                    returnDate = LocalDate.parse(returnDateField.getText().trim());
                } catch (DateTimeParseException failure) {
                    resultArea.setText("Enter a valid date in YYYY-MM-DD format.");
                    return;
                }

                MemberType returnedByType = (MemberType) returnerTypeBox.getSelectedItem();
                ItemCondition returnCondition = (ItemCondition) conditionBox.getSelectedItem();

                if (returnedByType == null || returnCondition == null) {
                    resultArea.setText("Select a returner type and return condition.");
                    return;
                }

                String description = descriptionField.getText().trim();

                if (returnCondition != ItemCondition.GOOD && description.isBlank()) {
                    resultArea.setText("Describe the damage before recording the return.");
                    return;
                }

                JComponent[] controls = {
                        loanIdField, returnerTypeBox, returnerIdField,
                        staffIdField, returnDateField, conditionBox,
                        descriptionField, returnButton
                };

                for (JComponent control : controls) {
                    control.setEnabled(false);
                }

                resultArea.setText("Recording return for loan #" + loanId + "...");

                SwingWorker<Loan, Void> worker = new SwingWorker<>() {
                    @Override
                    protected Loan doInBackground() {
                        JdbcLoanReturnService service = new JdbcLoanReturnService(new ConnectionFactory());

                        return service.returnLoan(
                                loanId,
                                returnedByType,
                                returnerId,
                                staffId,
                                returnDate,
                                returnCondition,
                                description);
                    }

                    @Override
                    protected void done() {
                        try {
                            Loan loan = get();

                            resultArea.setText(
                                    "Return recorded for loan #" + loan.getId()
                                            + "\nStatus: " + loan.getStatus()
                                            + "\nReturn date: " + loan.getReturnDate()
                                            + "\nReturn condition: " + loan.getReturnCondition()
                                            + "\nDescription: " + loan.getReturnDescription()
                                            + "\nItem status: " + loan.getItem().getStatus()
                                            + "\nAvailable for lending: "
                                            + (loan.getItem().isAvailable() ? "Yes" : "No"));

                            resultArea.setCaretPosition(0);
                        } catch (ExecutionException failure) {
                            resultArea.setText("Could not record return: "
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
            JPanel buttonPanel = new JPanel(
                    new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 0, 0));
            buttonPanel.add(returnButton);
            window.add(buttonPanel, BorderLayout.SOUTH);

            StaffUiTheme.decorateWorkflow(window, "LOANS", "Return equipment",
                    "Record the return and the condition of the equipment.");
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}