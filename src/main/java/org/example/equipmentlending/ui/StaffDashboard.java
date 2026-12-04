package org.example.equipmentlending.ui;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import javax.swing.JPanel;
import javax.swing.JButton;
import java.awt.GridLayout;
import javax.swing.BorderFactory;

public class StaffDashboard {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {

            JFrame window = new JFrame(
                    "Equipment Lending — Staff Dashboard");

            window.setSize(800, 500);
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            JPanel contentPanel = new JPanel(new BorderLayout(20, 20));
            contentPanel.setBorder(
                    BorderFactory.createEmptyBorder(25, 25, 25, 25));
            window.setContentPane(contentPanel);

            JLabel title = new JLabel(
                    "Staff Dashboard",
                    SwingConstants.CENTER);
            title.setBorder(
                    BorderFactory.createEmptyBorder(5, 0, 15, 0));
            window.add(title, BorderLayout.NORTH);
            JPanel navigationPanel = new JPanel(
                    new GridLayout(3, 2, 20, 20));

            JButton registrationButton = new JButton("Register Loan");
            registrationButton.addActionListener(event -> {
                StaffLoanRegistrationWindow.open();
            });

            JButton returnButton = new JButton("Return Equipment");
            returnButton.addActionListener(event -> {
                StaffLoanReturnWindow.open();
            });

            JButton lossButton = new JButton("Report Loss");
            lossButton.addActionListener(event -> {
                StaffLoanLossWindow.open();
            });

            JButton repairButton = new JButton("Declare Repair");
            repairButton.addActionListener(event -> {
                StaffItemRepairWindow.open();
            });
            JButton paymentButton = new JButton("Record Payment");
            paymentButton.addActionListener(event -> {
                StaffPaymentWindow.open();
            });
            JButton invoiceButton = new JButton("Manage Invoices");

            invoiceButton.addActionListener(event -> {
                StaffInvoiceWindow.open();
            });

            navigationPanel.add(registrationButton);
            navigationPanel.add(returnButton);
            navigationPanel.add(lossButton);
            navigationPanel.add(repairButton);
            navigationPanel.add(paymentButton);
            navigationPanel.add(invoiceButton);

            window.add(navigationPanel, BorderLayout.CENTER);

            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}