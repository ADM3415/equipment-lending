package org.example.equipmentlending.ui;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JButton;
import java.awt.BorderLayout;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.JOptionPane;
import javax.swing.BorderFactory;

import java.sql.Connection;

import java.time.LocalDate;

import java.util.concurrent.ExecutionException;

import javax.swing.SwingWorker;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Invoice;
import org.example.equipmentlending.service.JdbcInvoiceCreationService;
import org.example.equipmentlending.notification.InvoiceSender;
import org.example.equipmentlending.service.JdbcInvoiceDispatcher;
import org.example.equipmentlending.service.InvoiceDeliveryUncertainException;
import org.example.equipmentlending.repository.JdbcInvoiceRepository;
import org.example.equipmentlending.notification.EmailInvoiceSender;

public class StaffInvoiceWindow {

    public static JPanel createPanel() {
        JPanel contentPanel = new JPanel(new BorderLayout(15, 15));
        contentPanel.setBorder(
                BorderFactory.createEmptyBorder(20, 20, 20, 20));
        JPanel inputPanel = new JPanel(
                new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 10, 5));
        JLabel chargeIdLabel = new JLabel("Charge ID:");
        JTextField chargeIdField = new JTextField(12);
        chargeIdLabel.setLabelFor(chargeIdField);
        inputPanel.add(chargeIdLabel);
        inputPanel.add(chargeIdField);
        JButton createButton = new JButton("Create or view invoice");
        JButton sendButton = new JButton("Send invoice");
        sendButton.setEnabled(false);
        JPanel buttonPanel = new JPanel(
                new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
        buttonPanel.add(createButton);
        buttonPanel.add(sendButton);
        contentPanel.add(buttonPanel, BorderLayout.SOUTH);
        contentPanel.add(inputPanel, BorderLayout.NORTH);
        JTextArea invoiceDetails = new JTextArea();
        invoiceDetails.setMargin(new java.awt.Insets(10, 10, 10, 10));
        invoiceDetails.setEditable(false);
        invoiceDetails.setLineWrap(true);
        invoiceDetails.setWrapStyleWord(true);
        StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.INFO, "Enter a charge ID, then select Create or view invoice.");
        JScrollPane scrollPane = new JScrollPane(invoiceDetails);
        contentPanel.add(scrollPane, BorderLayout.CENTER);
        class InvoiceSelection {
            private Invoice invoice;

            void clear() {
                sendButton.setText("Send invoice");
                invoice = null;
                sendButton.setEnabled(false);
            }

            void select(Invoice loaded) {
                invoice = loaded;

                sendButton.setText(
                        loaded.isSent() ? "Resend invoice" : "Send invoice");
                sendButton.setEnabled(true);

                StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.SUCCESS, loaded.toString()
                        + "\nMarked as sent: " + (loaded.isSent() ? "Yes" : "No")
                        + "\nLast send attempt: "
                        + (loaded.getLastSendAttemptAt() == null
                                ? "Never"
                                : loaded.getLastSendAttemptAt()));

                invoiceDetails.setCaretPosition(0);
            }

            Invoice getInvoice() {
                return invoice;
            }

            void refreshAfterDispatch(int chargeId) {
                clear();
                StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.BUSY, "Refreshing invoice...");

                SwingWorker<Invoice, Void> refreshWorker = new SwingWorker<>() {
                    @Override
                    protected Invoice doInBackground() throws Exception {
                        ConnectionFactory factory = new ConnectionFactory();

                        try (Connection connection = factory.openConnection()) {
                            JdbcInvoiceRepository repository = new JdbcInvoiceRepository(connection);

                            return repository.findByChargeId(chargeId)
                                    .orElseThrow(() -> new IllegalStateException(
                                            "Invoice not found."));
                        }
                    }

                    @Override
                    protected void done() {
                        try {
                            select(get());
                        } catch (InterruptedException failure) {
                            Thread.currentThread().interrupt();
                            StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.WARNING, "Refresh interrupted. Reload manually.");
                        } catch (ExecutionException failure) {
                            StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.WARNING, 
                                    "Dispatch succeeded, but refresh failed: "
                                            + failure.getCause().getMessage());
                        } finally {
                            createButton.setEnabled(true);
                            chargeIdField.setEnabled(true);
                        }
                    }
                };

                refreshWorker.execute();
            }
        }

        InvoiceSelection selection = new InvoiceSelection();

        chargeIdField.getDocument().addDocumentListener(new DocumentListener() {
            private void inputChanged() {
                selection.clear();
                StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.INFO, "Enter a charge ID, then select Create or view invoice.");
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                inputChanged();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                inputChanged();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                inputChanged();
            }
        });
        createButton.addActionListener(event -> {
            selection.clear();
            String input = chargeIdField.getText().trim();
            int chargeId;

            try {
                chargeId = Integer.parseInt(input);
                if (chargeId <= 0) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException invalidInput) {
                StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.ERROR, "Enter a positive whole number for the charge ID.");
                chargeIdField.requestFocusInWindow();
                chargeIdField.selectAll();
                return;
            }

            createButton.setEnabled(false);
            chargeIdField.setEnabled(false);
            StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.BUSY, "Loading invoice for charge " + chargeId + "...");

            SwingWorker<Invoice, Void> worker = new SwingWorker<>() {
                @Override
                protected Invoice doInBackground() {
                    ConnectionFactory factory = new ConnectionFactory();
                    JdbcInvoiceCreationService service = new JdbcInvoiceCreationService(factory);
                    return service.createInvoice(chargeId, LocalDate.now());
                }

                @Override
                protected void done() {
                    try {
                        Invoice invoice = get();
                        selection.select(invoice);
                    } catch (InterruptedException failure) {
                        Thread.currentThread().interrupt();
                        StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.WARNING, "Loading the invoice was interrupted.");
                    } catch (ExecutionException failure) {
                        StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.ERROR, "Could not load the invoice: "
                                + failure.getCause().getMessage());
                    } finally {
                        chargeIdField.setEnabled(true);
                        createButton.setEnabled(true);
                    }
                }
            };

            worker.execute();
        });
        sendButton.addActionListener(event -> {
            Invoice invoice = selection.getInvoice();
            if (invoice == null) {
                return;
            }

            int choice = JOptionPane.showConfirmDialog(
                    contentPanel,
                    (invoice.isSent() ? "Resend invoice #" : "Send invoice #") + invoice.getId() + "?",
                    "Confirm invoice sending",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE);

            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
            int invoiceId = invoice.getId();
            int chargeId = invoice.getCharge().getId();
            sendButton.setEnabled(false);
            createButton.setEnabled(false);
            chargeIdField.setEnabled(false);

            StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.BUSY, "Sending invoice #" + invoiceId + "…");

            SwingWorker<Void, Void> sendWorker = new SwingWorker<>() {
                @Override
                protected Void doInBackground() {
                    InvoiceSender emailSender = new EmailInvoiceSender();

                    JdbcInvoiceDispatcher dispatcher = new JdbcInvoiceDispatcher(
                            new ConnectionFactory(),
                            emailSender);
                    dispatcher.sendInvoice(invoiceId);
                    return null;
                }

                @Override
                protected void done() {
                    boolean refreshStarted = false;
                    try {
                        get();
                        JOptionPane.showMessageDialog(contentPanel,
                                "Invoice #" + invoiceId + " was successfully sent.");
                        selection.refreshAfterDispatch(chargeId);
                        refreshStarted = true;
                    } catch (InterruptedException failure) {
                        Thread.currentThread().interrupt();
                        JOptionPane.showMessageDialog(contentPanel, "Waiting for dispatch was interrupted.");
                    } catch (ExecutionException failure) {
                        Throwable cause = failure.getCause();
                        if (!(cause instanceof InvoiceDeliveryUncertainException)
                                && StaffEmailSettings.isConfigurationFailure(cause)) {
                            int open = JOptionPane.showOptionDialog(contentPanel,
                                "Email authentication failed or email is not configured.\nCheck the billing address and Google app password in Settings.",
                                "Invoice dispatch", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE,
                                null, new Object[]{"Open email settings", "Close"}, "Open email settings");
                            if (open == 0) javax.swing.SwingUtilities.invokeLater(() -> StaffEmailSettings.open(contentPanel));
                        } else {
                            String message = cause instanceof InvoiceDeliveryUncertainException
                                    ? "Delivery status is uncertain. Check before retrying."
                                    : "Could not dispatch invoice: " + cause.getMessage();
                            JOptionPane.showMessageDialog(contentPanel, message,
                                    "Invoice dispatch", JOptionPane.ERROR_MESSAGE);
                        }
                    } finally {
                        if (!refreshStarted) {
                            selection.clear();
                            StaffUiTheme.feedback(invoiceDetails, StaffUiTheme.Feedback.WARNING, 
                                    "Reload the invoice to check its current status.");
                            createButton.setEnabled(true);
                            chargeIdField.setEnabled(true);
                        }
                    }
                }
            };

            sendWorker.execute();
        });
        return StaffUiTheme.decorateWorkflow(contentPanel, createButton, "FINANCE", "Manage invoices",
                "Create or retrieve an invoice, then send it when ready.");
    }
}
