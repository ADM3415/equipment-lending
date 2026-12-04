package org.example.equipmentlending.ui;

import javax.swing.*;
import java.awt.*;

public class StaffDashboard {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            StaffUiTheme.install();
            JFrame window = new JFrame("Equipment Lending — Staff Dashboard");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            JPanel root = new JPanel(new BorderLayout(24, 24));
            root.setBorder(BorderFactory.createEmptyBorder(28, 30, 24, 30));
            root.add(StaffUiTheme.heading("EQUIPMENT LENDING  /  STAFF WORKSPACE",
                    "Operations dashboard", "Manage equipment circulation and financial operations."), BorderLayout.NORTH);
            JPanel modules = new JPanel(new GridLayout(2, 3, 14, 14));
            modules.setOpaque(false);
            modules.add(StaffUiTheme.navigationCard("01  /  LOANS", "Register Loan",
                    "Create a new equipment loan", StaffLoanRegistrationWindow::open));
            modules.add(StaffUiTheme.navigationCard("02  /  LOANS", "Return Equipment",
                    "Record a return and condition", StaffLoanReturnWindow::open));
            modules.add(StaffUiTheme.navigationCard("03  /  EQUIPMENT", "Report Loss",
                    "Record lost equipment", StaffLoanLossWindow::open));
            modules.add(StaffUiTheme.navigationCard("04  /  EQUIPMENT", "Declare Repair",
                    "Mark equipment as repaired", StaffItemRepairWindow::open));
            modules.add(StaffUiTheme.navigationCard("05  /  FINANCE", "Record Payment",
                    "Record a received payment", StaffPaymentWindow::open));
            modules.add(StaffUiTheme.navigationCard("06  /  FINANCE", "Manage Invoices",
                    "Create, view and send invoices", StaffInvoiceWindow::open));
            root.add(modules, BorderLayout.CENTER);
            JPanel footer = new JPanel(new BorderLayout());
            footer.setOpaque(false);
            footer.add(StaffUiTheme.label("6 WORKFLOWS", 12, true, StaffUiTheme.MUTED), BorderLayout.WEST);
            footer.add(StaffUiTheme.label("Equipment Lending  •  Staff application", 12, false, StaffUiTheme.MUTED), BorderLayout.EAST);
            root.add(footer, BorderLayout.SOUTH);
            window.setContentPane(root);
            window.pack();
            Dimension packed = window.getSize();
            window.setMinimumSize(new Dimension(Math.max(820, packed.width), Math.max(480, packed.height)));
            window.setSize(Math.max(1040, packed.width), Math.max(600, packed.height));
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}
