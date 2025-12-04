package bank;

import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Scanner;
import java.util.regex.Pattern;

public class Bank_management_system {
    // ----------------- DB config -----------------
    static final String JDBC_URL = "jdbc:mysql://localhost:3306/bank";
    static final String JDBC_USER = "root";
    static final String JDBC_PASS = "";
    static Connection conn;

    // ----------------- Admin credentials (change as needed) -----------------
    static final String ADMIN_USER = "admin";
    static final String ADMIN_PASS = "admin123";

    // ----------------- Account start (10-digit) -----------------
    // initial starting account number if DB empty
    static final int START_ACCOUNT_NUMBER = 1_000_000_001; // 10-digit start

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            conn = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
            System.out.println(" Connected to Database!");

            int choice;
            do {
                System.out.println("\n===  BANK MANAGEMENT SYSTEM ===");
                System.out.println("1. New User Registration");
                System.out.println("2. Login (Customer)");
                System.out.println("3. Exit");
                System.out.println("4. Admin Login");
                System.out.print("Enter your choice: ");
                choice = readInt(sc);

                switch (choice) {
                    case 1 -> registerUser(sc);
                    case 2 -> login(sc);
                    case 3 -> System.out.println(" Thank you for using the Bank System!");
                    case 4 -> adminLogin(sc);
                    default -> System.out.println(" Invalid choice!");
                }
            } while (choice != 3);

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            try {
                if (conn != null) conn.close();
                sc.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    // ---------------- Helper input utilities ----------------
    static int readInt(Scanner sc) {
        while (true) {
            String line = sc.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.print("Please enter a valid integer: ");
            }
        }
    }

    static double readDouble(Scanner sc, String prompt) {
        System.out.print(prompt);
        while (true) {
            String line = sc.nextLine().trim();
            try {
                return Double.parseDouble(line);
            } catch (NumberFormatException e) {
                System.out.print("Please enter a valid number: ");
            }
        }
    }

    // ---------------- Register New User (no PIN here) ----------------
    static void registerUser(Scanner sc) {
        try {
            System.out.println("\n=== New User Registration ===");

            String name;
            while (true) {
                System.out.print("Enter Full Name: ");
                name = sc.nextLine().trim();
                if (!name.isEmpty() && name.matches("[a-zA-Z ]+")) break;
                System.out.println(" Invalid Name! Only letters and spaces allowed.");
            }

            String email;
            while (true) {
                System.out.print("Enter Email: ");
                email = sc.nextLine().trim();
                if (isValidEmail(email)) break;
                System.out.println(" Invalid Email Format or domain not allowed!");
            }

            String dob;
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
            while (true) {
                System.out.print("Enter Date of Birth (YYYY-MM-DD): ");
                dob = sc.nextLine().trim();
                try {
                    LocalDate date = LocalDate.parse(dob, formatter);
                    LocalDate today = LocalDate.now();
                    LocalDate hundredYearsAgo = today.minusYears(150);

                    if (date.isAfter(today)) {
                        System.out.println("Date of birth cannot be in the future!");
                    } else if (date.isBefore(hundredYearsAgo)) {
                        System.out.println("Date of birth cannot be more than 100 years ago!");
                    } else {
                        break;  // valid DOB
                    }
                } catch (DateTimeParseException e) {
                    System.out.println("Invalid date format! Use YYYY-MM-DD.");
                }
            }
           

            String aadhar;
            while (true) {
                System.out.print("Enter Aadhar Number (12 digits): ");
                aadhar = sc.nextLine().trim();
                if (aadhar.matches("\\d{12}")) break;
                System.out.println(" Invalid Aadhar! Must be 12 digits.");
            }

            String pan;
            while (true) {
                System.out.print("Enter PAN Number (e.g., ABCDE1234F): ");
                pan = sc.nextLine().trim().toUpperCase();
                if (pan.matches("[A-Z]{5}[0-9]{4}[A-Z]{1}")) break;
                System.out.println(" Invalid PAN format!");
            }

            String pass;
            while (true) {
                System.out.print("Create Password (min 6 chars, include number & symbol): ");
                pass = sc.nextLine().trim();
                if (isValidPassword(pass)) break;
                System.out.println(" Weak Password! Must contain a number & symbol.");
            }

            double amount;
            while (true) {
                amount = readDouble(sc, "Enter Initial Deposit: ");
                if (amount >= 1000) break;
                System.out.println(" Minimum opening balance should be ₹1000.");
            }

            // compute next 10-digit account number (safe to fit into int if start <= 2147483647)
            int nextAccNo = getNextAccountNumber();

            // Insert explicitly with acc_no so we preserve 10-digit format
            String sql = "INSERT INTO users (acc_no, name, email, dob, aadhar_no, pan_no, password, balance) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setInt(1, nextAccNo);
            ps.setString(2, name);
            ps.setString(3, email);
            ps.setString(4, dob);
            ps.setString(5, aadhar);
            ps.setString(6, pan);
            ps.setString(7, pass);
            ps.setDouble(8, amount);

            int rows = ps.executeUpdate();
            if (rows > 0) {
                System.out.println("\n Registration Successful!");
                System.out.println("Welcome, " + name + "!");
                System.out.println("Your Account Number is: " + nextAccNo);
            }

        } catch (SQLIntegrityConstraintViolationException e) {
            System.out.println("Duplicate Entry: Aadhar, PAN, or Email already exists.");
        } catch (SQLException se) {
            System.out.println("SQL Error: " + se.getMessage());
            System.out.println("Make sure your `users` table has columns: (acc_no INT PK, name, email, dob, aadhar_no, pan_no, password, balance).");
            se.printStackTrace();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // helper to compute next account number (10-digit)
    static int getNextAccountNumber() throws SQLException {
        String q = "SELECT MAX(acc_no) AS maxacc FROM users";
        PreparedStatement ps = conn.prepareStatement(q);
        ResultSet rs = ps.executeQuery();
        if (rs.next()) {
            long max = rs.getLong("maxacc");
            if (max == 0) {
                return START_ACCOUNT_NUMBER;
            } else {
                long next = max + 1;
                // safety: if next exceeds Integer.MAX_VALUE, throw (unlikely for typical test DB)
                if (next > Integer.MAX_VALUE) {
                    throw new SQLException("Account number overflow. Please change datatype to BIGINT in DB.");
                }
                return (int) next;
            }
        } else {
            return START_ACCOUNT_NUMBER;
        }
    }

    // ---------------- Login ----------------
    static void login(Scanner sc) {
        try {
            // Show first 8 digits (for demo, fetch from DB or generate a way to show)
            System.out.print("\nEnter last 2 digits of your Account Number: ");
            String lastTwo = sc.nextLine().trim();

            if (!lastTwo.matches("\\d{2}")) {
                System.out.println("Invalid input! Must be 2 digits.");
                return;
            }

            // Find matching account number
            String sql = "SELECT * FROM users WHERE acc_no LIKE ?";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setString(1, "%" + lastTwo);  // matches any account ending with last 2 digits
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                System.out.print("Enter Password: ");
                String pass = sc.nextLine();

                if (rs.getString("password").equals(pass)) {
                    System.out.println("Login Successful! Welcome " + rs.getString("name"));
                    userMenu(sc, rs.getInt("acc_no"));
                } else {
                    System.out.println("Incorrect Password!");
                }
            } else {
                System.out.println("No account found with that last 2 digits.");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    // ---------------- User Menu (includes Set/Change PIN) ----------------
    static void userMenu(Scanner sc, int acc_no) throws SQLException {
        int choice;
        do {
            System.out.println("\n=== USER MENU ===");
            System.out.println("1. Check Balance");
            System.out.println("2. Deposit");
            System.out.println("3. Withdraw");
            System.out.println("4. View Transactions (All)");
            System.out.println("5. View Last 5 Transactions");
            System.out.println("6. Transfer Money");
            System.out.println("7. Print Mini-statement (Account Details)");
            System.out.println("8. Update Name");
            System.out.println("9. Set / Change PIN");       // <- set/change PIN after login (Option B)
            System.out.println("10. Logout");
            System.out.print("Enter your choice: ");
            choice = readInt(sc);

            switch (choice) {
                case 1 -> checkBalance(acc_no);
                case 2 -> deposit(sc, acc_no);
                case 3 -> withdraw(sc, acc_no);
                case 4 -> viewTransactions(acc_no);
                case 5 -> viewLastNTransactions(acc_no, 5);
                case 6 -> transferMoneyUser(sc, acc_no);
                case 7 -> printAccountDetails(acc_no);
                case 8 -> updateAccountNameUser(sc, acc_no);
                case 9 -> setOrChangePin(sc, acc_no);
                case 10 -> System.out.println("Logged out!");
                default -> System.out.println("Invalid choice!");
            }
        } while (choice != 10);
    }

    // ---------------- Check Balance ----------------
    static void checkBalance(int acc_no) throws SQLException {
        String sql = "SELECT balance FROM users WHERE acc_no = ?";
        PreparedStatement ps = conn.prepareStatement(sql);
        ps.setInt(1, acc_no);
        ResultSet rs = ps.executeQuery();

        if (rs.next()) {
            System.out.println("Current Balance: ₹" + rs.getDouble("balance"));
        } else {
            System.out.println("Account not found.");
        }
    }

    // ---------------- Deposit Money ----------------
    static void deposit(Scanner sc, int acc_no) throws SQLException {
        double amount = readDouble(sc, "Enter amount to deposit: ");

        if (amount <= 0) {
            System.out.println("Invalid amount!");
            return;
        }

        String sql = "UPDATE users SET balance = balance + ? WHERE acc_no = ?";
        PreparedStatement ps = conn.prepareStatement(sql);
        ps.setDouble(1, amount);
        ps.setInt(2, acc_no);
        int updated = ps.executeUpdate();

        if (updated > 0) {
            recordTransaction(acc_no, "DEPOSIT", amount);
            System.out.println("Deposit Successful!");
        } else {
            System.out.println("Account not found. Deposit failed.");
        }
    }

    // ---------------- Withdraw Money ----------------
    static void withdraw(Scanner sc, int acc_no) throws SQLException {
        double amount = readDouble(sc, "Enter amount to withdraw: ");

        if (amount <= 0) {
            System.out.println("Invalid amount!");
            return;
        }

        // confirm PIN for withdrawal
        if (!verifyPin(sc, acc_no)) {
            System.out.println("PIN verification failed. Transaction aborted.");
            return;
        }

        String checkSql = "SELECT balance FROM users WHERE acc_no = ?";
        PreparedStatement ps1 = conn.prepareStatement(checkSql);
        ps1.setInt(1, acc_no);
        ResultSet rs = ps1.executeQuery();

        if (rs.next()) {
            double balance = rs.getDouble("balance");
            if (balance >= amount) {
                String sql = "UPDATE users SET balance = balance - ? WHERE acc_no = ?";
                PreparedStatement ps2 = conn.prepareStatement(sql);
                ps2.setDouble(1, amount);
                ps2.setInt(2, acc_no);
                ps2.executeUpdate();

                recordTransaction(acc_no, "WITHDRAW", amount);
                System.out.println("Withdrawal Successful!");
            } else {
                System.out.println("Insufficient Balance!");
            }
        } else {
            System.out.println("Account not found.");
        }
    }

    // ---------------- View Transactions (All) ----------------
    static void viewTransactions(int acc_no) throws SQLException {
        String sql = "SELECT * FROM transactions WHERE acc_no = ? ORDER BY date DESC";
        PreparedStatement ps = conn.prepareStatement(sql);
        ps.setInt(1, acc_no);
        ResultSet rs = ps.executeQuery();

        System.out.println("\n--- Transaction History ---");
        boolean any = false;
        while (rs.next()) {
            any = true;
            System.out.printf("%s | %s | ₹%.2f%n",
                    rs.getTimestamp("date"),
                    rs.getString("type"),
                    rs.getDouble("amount"));
        }
        if (!any) System.out.println("No transactions found.");
    }

    // ---------------- View last N transactions ----------------
    static void viewLastNTransactions(int acc_no, int n) throws SQLException {
        String sql = "SELECT * FROM transactions WHERE acc_no = ? ORDER BY date DESC LIMIT ?";
        PreparedStatement ps = conn.prepareStatement(sql);
        ps.setInt(1, acc_no);
        ps.setInt(2, n);
        ResultSet rs = ps.executeQuery();

        System.out.println("\n--- Last " + n + " Transactions ---");
        boolean any = false;
        while (rs.next()) {
            any = true;
            System.out.printf("%s | %s | ₹%.2f%n",
                    rs.getTimestamp("date"),
                    rs.getString("type"),
                    rs.getDouble("amount"));
        }
        if (!any) System.out.println("No transactions found.");
    }

    // ---------------- Record Transaction ----------------
    static void recordTransaction(int acc_no, String type, double amount) throws SQLException {
        String sql = "INSERT INTO transactions (acc_no, type, amount) VALUES (?, ?, ?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        ps.setInt(1, acc_no);
        ps.setString(2, type);
        ps.setDouble(3, amount);
        ps.executeUpdate();
    }

    // ---------------- ADMIN LOGIN ----------------
    static void adminLogin(Scanner sc) {
        System.out.print("\nEnter Admin Username: ");
        String user = sc.nextLine().trim();
        System.out.print("Enter Admin Password: ");
        String pwd = sc.nextLine().trim();

        if (user.equals(ADMIN_USER) && pwd.equals(ADMIN_PASS)) {
            System.out.println("Admin Login Successful!");
            adminMenu(sc);
        } else {
            System.out.println("Invalid Admin Credentials!");
        }
    }

    // ---------------- ADMIN MENU ----------------
    static void adminMenu(Scanner sc) {
        int choice;
        do {
            System.out.println("\n=== ADMIN MENU ===");
            System.out.println("1. View All Bank Accounts");
            System.out.println("2. Delete Account");
            System.out.println("3. Update Account Holder Name");
            System.out.println("4. Transfer Money (Admin)");
            System.out.println("5. Show Total Number of Accounts");
            System.out.println("6. Print Account Details (Mini-statement)");
            System.out.println("7. View Last 5 Transactions (any account)");
            System.out.println("8. Logout");
            System.out.print("Enter choice: ");
            choice = readInt(sc);

            switch (choice) {
                case 1 -> viewAllAccounts();
                case 2 -> deleteAccount(sc);
                case 3 -> updateAccountNameAdmin(sc);
                case 4 -> transferMoneyAdmin(sc);
                case 5 -> showTotalAccounts();
                case 6 -> {
                    System.out.print("Enter account number: ");
                    int acc = readInt(sc);
                    printAccountDetails(acc);
                }
                case 7 -> {
                    System.out.print("Enter account number: ");
                    int acc = readInt(sc);
                    try { viewLastNTransactions(acc, 5); } catch (SQLException e) { e.printStackTrace(); }
                }
                case 8 -> System.out.println("Admin Logged Out!");
                default -> System.out.println("Invalid choice!");
            }
        } while (choice != 8);
    }

    // ---------------- VIEW ALL ACCOUNTS ----------------
    static void viewAllAccounts() {
        try {
            String sql = "SELECT acc_no, name, email, balance FROM users";
            PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery();

            System.out.println("\n--- ALL BANK ACCOUNTS ---");
            System.out.println("ACC_NO | NAME | EMAIL | BALANCE");

            boolean any = false;
            while (rs.next()) {
                any = true;
                System.out.printf("%d | %s | %s | ₹%.2f%n",
                        rs.getLong("acc_no"),
                        rs.getString("name"),
                        rs.getString("email"),
                        rs.getDouble("balance"));
            }
            if (!any) System.out.println("No accounts found.");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ---------------- DELETE ACCOUNT (ADMIN) ----------------
    static void deleteAccount(Scanner sc) {
        try {
            System.out.print("Enter account number to delete: ");
            int accNo = readInt(sc);
            System.out.print("Are you sure? Type YES to confirm: ");
            String confirm = sc.nextLine().trim();
            if (!confirm.equalsIgnoreCase("YES")) {
                System.out.println("Deletion cancelled.");
                return;
            }

            // Delete transactions first (to respect FK if present)
            PreparedStatement tps = conn.prepareStatement("DELETE FROM transactions WHERE acc_no = ?");
            tps.setInt(1, accNo);
            tps.executeUpdate();

            PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE acc_no = ?");
            ps.setInt(1, accNo);
            int rows = ps.executeUpdate();
            if (rows > 0) {
                System.out.println("Account deleted successfully!");
            } else {
                System.out.println("Account not found.");
            }
        } catch (Exception e) {
            System.out.println("Error deleting account: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ---------------- UPDATE ACCOUNT NAME (ADMIN) ----------------
    static void updateAccountNameAdmin(Scanner sc) {
        try {
            System.out.print("Enter account number: ");
            int accNo = readInt(sc);
            System.out.print("Enter new account holder name: ");
            String newName = sc.nextLine().trim();
            if (newName.isEmpty() || !newName.matches("[a-zA-Z ]+")) {
                System.out.println("Invalid name!");
                return;
            }
            PreparedStatement ps = conn.prepareStatement("UPDATE users SET name = ? WHERE acc_no = ?");
            ps.setString(1, newName);
            ps.setInt(2, accNo);
            int rows = ps.executeUpdate();
            if (rows > 0) System.out.println("Account holder name updated successfully!");
            else System.out.println("Account not found!");
        } catch (Exception e) {
            System.out.println("Error updating name: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ---------------- UPDATE ACCOUNT NAME (USER) ----------------
    static void updateAccountNameUser(Scanner sc, int accNo) {
        try {
            System.out.print("Enter new account holder name: ");
            String newName = sc.nextLine().trim();
            if (newName.isEmpty() || !newName.matches("[a-zA-Z ]+")) {
                System.out.println("Invalid name!");
                return;
            }
            // verify PIN for safety
            if (!verifyPin(sc, accNo)) {
                System.out.println("PIN verification failed.");
                return;
            }
            PreparedStatement ps = conn.prepareStatement("UPDATE users SET name = ? WHERE acc_no = ?");
            ps.setString(1, newName);
            ps.setInt(2, accNo);
            int rows = ps.executeUpdate();
            if (rows > 0) System.out.println("Name updated successfully!");
            else System.out.println("Account not found!");
        } catch (Exception e) {
            System.out.println("Error updating name: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ---------------- SET or CHANGE PIN (after login) ----------------
    static void setOrChangePin(Scanner sc, int accNo) {
        try {
            System.out.print("Enter new 4-digit PIN: ");
            String pin = sc.nextLine().trim();
            if (!pin.matches("\\d{4}")) {
                System.out.println("Invalid PIN! Must be 4 digits.");
                return;
            }

            PreparedStatement ps = conn.prepareStatement("UPDATE users SET pin = ? WHERE acc_no = ?");
            ps.setString(1, pin);
            ps.setInt(2, accNo);
            int rows = ps.executeUpdate();
            if (rows > 0) System.out.println("PIN set/changed successfully!");
            else System.out.println("Account not found!");
        } catch (Exception e) {
            System.out.println("Error setting PIN: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ---------------- TRANSFER MONEY (USER) ----------------
    static void transferMoneyUser(Scanner sc, int senderAcc) {
        try {
            System.out.print("Enter receiver account number: ");
            int receiver = readInt(sc);

            if (receiver == senderAcc) {
                System.out.println("You cannot transfer money to your own account!");
                return;
            }

            // Check receiver exists
            String checkReceiver = "SELECT balance FROM users WHERE acc_no = ?";
            PreparedStatement ps1 = conn.prepareStatement(checkReceiver);
            ps1.setInt(1, receiver);
            ResultSet rs1 = ps1.executeQuery();
            if (!rs1.next()) {
                System.out.println("Receiver account does not exist!");
                return;
            }

            // Ask for PIN
            if (!verifyPin(sc, senderAcc)) {
                System.out.println("Incorrect PIN!");
                return;
            }

            double amount = readDouble(sc, "Enter amount to transfer: ");
            if (amount <= 0) {
                System.out.println("Invalid amount!");
                return;
            }

            // Attempt transfer
            boolean ok = transferMoneyTransactional(senderAcc, receiver, amount);
            if (ok) System.out.println("₹" + amount + " transferred successfully to Account " + receiver);
        } catch (Exception e) {
            System.out.println("Transfer failed: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ---------------- TRANSFER MONEY (ADMIN) ----------------
    static void transferMoneyAdmin(Scanner sc) {
        try {
            System.out.print("Enter sender account number: ");
            int sender = readInt(sc);
            System.out.print("Enter receiver account number: ");
            int receiver = readInt(sc);
            double amount = readDouble(sc, "Enter amount to transfer: ");

            boolean ok = transferMoneyTransactional(sender, receiver, amount);
            if (ok) System.out.println("Transfer successful!");
        } catch (Exception e) {
            System.out.println("Transfer failed: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ---------------- TRANSFER - Transactional helper ----------------
    static boolean transferMoneyTransactional(int sender, int receiver, double amount) {
        if (amount <= 0) {
            System.out.println("Invalid amount.");
            return false;
        }
        try {
            conn.setAutoCommit(false);

            // deduct from sender if sufficient balance
            PreparedStatement ps1 = conn.prepareStatement(
                    "UPDATE users SET balance = balance - ? WHERE acc_no = ? AND balance >= ?");
            ps1.setDouble(1, amount);
            ps1.setInt(2, sender);
            ps1.setDouble(3, amount);
            int r1 = ps1.executeUpdate();

            if (r1 == 0) {
                System.out.println("Sender not found or insufficient balance.");
                conn.rollback();
                conn.setAutoCommit(true);
                return false;
            }

            // add to receiver
            PreparedStatement ps2 = conn.prepareStatement("UPDATE users SET balance = balance + ? WHERE acc_no = ?");
            ps2.setDouble(1, amount);
            ps2.setInt(2, receiver);
            int r2 = ps2.executeUpdate();

            if (r2 == 0) {
                System.out.println("Receiver account not found.");
                conn.rollback();
                conn.setAutoCommit(true);
                return false;
            }

            // record transactions for both accounts
            recordTransaction(sender, "TRANSFER_OUT to " + receiver, amount);
            recordTransaction(receiver, "TRANSFER_IN from " + sender, amount);

            conn.commit();
            conn.setAutoCommit(true);
            return true;
        } catch (Exception e) {
            try { conn.rollback(); } catch (Exception ex) {}
            try { conn.setAutoCommit(true); } catch (Exception ex) {}
            System.out.println("Transfer failed: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    // ---------------- SHOW TOTAL ACCOUNTS (ADMIN) ----------------
    static void showTotalAccounts() {
        try {
            String query = "SELECT COUNT(*) AS total FROM users";
            PreparedStatement ps = conn.prepareStatement(query);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                System.out.println("Total accounts in bank: " + rs.getInt("total"));
            }
        } catch (Exception e) {
            System.out.println("Error fetching count: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ---------------- PRINT ACCOUNT DETAILS (MINI-STATEMENT) ----------------
    static void printAccountDetails(int accNo) {
        try {
            PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE acc_no = ?");
            ps.setInt(1, accNo);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                System.out.println("\n===== ACCOUNT DETAILS =====");
                System.out.println("Account Number : " + rs.getLong("acc_no"));
                System.out.println("Full Name      : " + rs.getString("name"));
                System.out.println("Email          : " + rs.getString("email"));
                try { System.out.println("DOB            : " + rs.getString("dob")); } catch (Exception ignored) {}
                try { System.out.println("Aadhar No      : " + rs.getString("aadhar_no")); } catch (Exception ignored) {}
                System.out.println("Balance        : ₹" + rs.getDouble("balance"));
                System.out.println("===========================\n");

                // also print last 5 transactions
                viewLastNTransactions(accNo, 5);
            } else {
                System.out.println("Account not found!");
            }
        } catch (Exception e) {
            System.out.println("Error fetching details: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ---------------- PIN verification helper ----------------
    static boolean verifyPin(Scanner sc, int accNo) {
        try {
            System.out.print("Enter 4-digit PIN: ");
            String inputPin = sc.nextLine().trim();
            PreparedStatement ps = conn.prepareStatement("SELECT pin FROM users WHERE acc_no = ?");
            ps.setInt(1, accNo);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String realPin = rs.getString("pin");
                if (realPin == null) {
                    System.out.println("No PIN set for this account. Please set PIN first (User Menu -> Set / Change PIN).");
                    return false;
                }
                return realPin.equals(inputPin);
            }
        } catch (Exception e) {
            System.out.println("Error verifying PIN: " + e.getMessage());
            e.printStackTrace();
        }
        return false;
    }

    // ---------------- EMAIL & PASSWORD validation ----------------
    static boolean isValidEmail(String email) {
        if (email == null) return false;
        email = email.trim();
        // basic RFC-like local@domain structure
        if (!Pattern.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", email)) {
            return false;
        }
        
        String allowedTlds = "(com|net|org|in|edu|gov|co|io|biz|info|mil|tech|online|xyz|ai)";
       
        String domain = email.substring(email.indexOf('@') + 1).toLowerCase();
        if (!domain.matches("^[A-Za-z0-9.-]+\\." + allowedTlds + "$")) {
            return false;
        }
        // domain should not start or end with hyphen or dot; and no consecutive dots
        if (domain.startsWith("-") || domain.endsWith("-") || domain.startsWith(".") || domain.endsWith(".") || domain.contains("..")) {
            return false;
        }
        return true;
    }

    static boolean isValidPassword(String password) {
        return password.length() >= 6 &&
                password.matches(".*[0-9].*") &&
                password.matches(".*[!@#$%^&*(),.?\":{}|<>].*");
    }
}
