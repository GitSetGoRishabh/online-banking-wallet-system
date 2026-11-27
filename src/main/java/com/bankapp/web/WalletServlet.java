package com.bankapp.web;

import com.bankapp.dao.WalletDao;
import com.bankapp.model.TransferDraft;
import com.bankapp.util.Passwords;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.*;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;

@WebServlet(urlPatterns = {"/home", "/login", "/register", "/logout", "/help", "/about",
        "/customer/dashboard", "/customer/account", "/customer/beneficiaries", "/customer/transfer",
        "/customer/confirm", "/customer/confirmation", "/customer/history", "/customer/profile",
        "/admin/dashboard", "/admin/users", "/admin/transactions"}, loadOnStartup = 1)
public final class WalletServlet extends HttpServlet {
    private static final int PAGE_SIZE = 20;
    private WalletDao dao;
    private String dummyHash;

    @Override
    public void init() throws ServletException {
        String url = setting("WALLET_JDBC_URL", "jdbc:mysql://127.0.0.1:3306/online_wallet");
        if (url.startsWith("jdbc:mysql:")) {
            try {
                Class.forName("com.mysql.cj.jdbc.Driver");
            } catch (ClassNotFoundException e) {
                throw new ServletException("MySQL JDBC driver is missing", e);
            }
        }
        dao = new WalletDao(url,
                setting("WALLET_DB_USER", "wallet_app"), setting("WALLET_DB_PASSWORD", ""));
        getServletContext().setAttribute("walletDao", dao);
        dummyHash = Passwords.hash(Passwords.randomHex(32));
    }

    private static String setting(String key, String fallback) {
        return System.getenv().getOrDefault(key, fallback);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {
        try {
            show(req, res);
        } catch (SQLException e) {
            throw new ServletException("Could not load the requested page", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {
        String path = req.getServletPath();
        try {
            switch (path) {
                case "/register":
                    if (alreadySignedIn(req, res)) return;
                    String name = required(req, "name", "Name", 100);
                    String email = email(req);
                    String password = required(req, "password", "Password", 128, false);
                    if (password.length() < 10) throw new IllegalArgumentException("Use at least 10 characters for your password.");
                    dao.register(name, email, Passwords.hash(password));
                    flash(req, "Wallet created. Sign in to continue.");
                    redirect(req, res, "/login");
                    return;
                case "/login":
                    if (alreadySignedIn(req, res)) return;
                    Map<String, Object> user = dao.login(email(req));
                    String submitted = required(req, "password", "Password", 128, false);
                    boolean valid = Passwords.matches(submitted, (String) user.getOrDefault("password_hash", dummyHash));
                    if (!valid || !"ACTIVE".equals(user.get("status"))) {
                        throw new IllegalArgumentException("Sign-in failed. Check your credentials or contact the administrator.");
                    }
                    req.getSession().invalidate();
                    HttpSession signedIn = req.getSession(true);
                    signedIn.setAttribute("userId", ((Number) user.get("id")).longValue());
                    redirect(req, res, dashboard(user));
                    return;
                case "/logout":
                    req.getSession().invalidate();
                    redirect(req, res, "/login");
                    return;
                case "/customer/beneficiaries":
                    if ("remove".equals(req.getParameter("action"))) {
                        dao.removeBeneficiary(userId(req), positiveId(req, "beneficiaryId"));
                        flash(req, "Beneficiary removed.");
                    } else {
                        String number = required(req, "accountNumber", "Wallet number", 16).toUpperCase(Locale.ROOT);
                        if (!number.matches("[0-9A-F]{16}")) {
                            throw new IllegalArgumentException("Enter the 16-character wallet number.");
                        }
                        dao.saveBeneficiary(userId(req), number, required(req, "nickname", "Nickname", 100));
                        flash(req, "Beneficiary added.");
                    }
                    redirect(req, res, path);
                    return;
                case "/customer/transfer":
                    long beneficiaryId = positiveId(req, "beneficiaryId");
                    Map<String, Object> beneficiary = dao.beneficiary(userId(req), beneficiaryId);
                    if (!"ACTIVE".equals(beneficiary.get("status"))) {
                        throw new IllegalArgumentException("Select an active saved beneficiary.");
                    }
                    String raw = required(req, "amount", "Amount", 16);
                    if (!raw.matches("[0-9]{1,13}(\\.[0-9]{1,2})?") || new BigDecimal(raw).signum() <= 0) {
                        throw new IllegalArgumentException("Enter a positive amount with up to two decimal places.");
                    }
                    TransferDraft draft = new TransferDraft(beneficiaryId,
                            beneficiary.get("nickname") + " · " + beneficiary.get("account_number"),
                            new BigDecimal(raw).setScale(2));
                    req.getSession().setAttribute("draft", draft);
                    redirect(req, res, "/customer/confirm");
                    return;
                case "/customer/confirm":
                    TransferDraft pending = (TransferDraft) req.getSession().getAttribute("draft");
                    if (pending == null || pending.expired() || !pending.getReference().equals(req.getParameter("reference"))) {
                        throw new IllegalArgumentException("This confirmation expired or was replaced. Start a new transfer.");
                    }
                    dao.transfer(userId(req), pending);
                    redirect(req, res, "/customer/confirmation?reference=" + pending.getReference());
                    return;
                case "/customer/profile":
                    dao.rename(userId(req), required(req, "name", "Name", 100));
                    flash(req, "Profile updated.");
                    redirect(req, res, path);
                    return;
                case "/admin/users":
                    String action = req.getParameter("action");
                    if (!"block".equals(action) && !"unblock".equals(action)) {
                        throw new IllegalArgumentException("Choose an account action.");
                    }
                    dao.setBlocked(positiveId(req, "userId"), "block".equals(action));
                    flash(req, "Customer status updated.");
                    redirect(req, res, path);
                    return;
                default:
                    res.sendError(405);
            }
        } catch (IllegalArgumentException e) {
            res.setStatus(400);
            req.setAttribute("error", e.getMessage());
            try {
                if ("/customer/confirm".equals(path)) {
                    loadTransfer(req);
                    render(req, res, "transfer", "Send money");
                } else {
                    show(req, res);
                }
            } catch (SQLException databaseError) {
                throw new ServletException("Could not load the requested page", databaseError);
            }
        } catch (SQLException e) {
            throw new ServletException("Could not complete the operation", e);
        }
    }

    private void show(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException, SQLException {
        switch (req.getServletPath()) {
            case "/home":
                if (!alreadySignedIn(req, res)) render(req, res, "home", "Online Banking Wallet");
                break;
            case "/login":
                if (!alreadySignedIn(req, res)) render(req, res, "login", "Sign in");
                break;
            case "/register":
                if (!alreadySignedIn(req, res)) render(req, res, "register", "Create a wallet");
                break;
            case "/help":
                render(req, res, "help", "Help");
                break;
            case "/about":
                render(req, res, "about", "About");
                break;
            case "/customer/dashboard":
                Map<String, Object> dashboardAccount = dao.account(userId(req));
                req.setAttribute("account", dashboardAccount);
                req.setAttribute("transactions", dao.history(accountId(dashboardAccount), false, 5, 0));
                render(req, res, "dashboard", "My wallet");
                break;
            case "/customer/account":
                req.setAttribute("account", dao.account(userId(req)));
                render(req, res, "account", "Account details");
                break;
            case "/customer/profile":
                render(req, res, "profile", "My profile");
                break;
            case "/customer/beneficiaries":
                req.setAttribute("beneficiaries", dao.beneficiaries(userId(req)));
                render(req, res, "beneficiaries", "Beneficiaries");
                break;
            case "/customer/transfer":
                loadTransfer(req);
                render(req, res, "transfer", "Send money");
                break;
            case "/customer/confirm":
                TransferDraft draft = (TransferDraft) req.getSession().getAttribute("draft");
                if (draft == null || draft.expired()) {
                    redirect(req, res, "/customer/transfer");
                    return;
                }
                req.setAttribute("draft", draft);
                render(req, res, "confirm", "Review transfer");
                break;
            case "/customer/confirmation":
                Map<String, Object> receipt = dao.receipt(accountId(dao.account(userId(req))), req.getParameter("reference"));
                if (receipt.isEmpty()) {
                    res.sendError(404);
                    return;
                }
                req.setAttribute("receipt", receipt);
                render(req, res, "receipt", "Transfer result");
                break;
            case "/customer/history":
                loadHistory(req, false);
                render(req, res, "history", "Transaction history");
                break;
            case "/admin/dashboard":
                req.setAttribute("totals", dao.totals());
                req.setAttribute("transactions", dao.history(0, true, 5, 0));
                render(req, res, "admin", "Admin dashboard");
                break;
            case "/admin/users":
                int page = page(req);
                req.setAttribute("customers", paginate(req, dao.customers(PAGE_SIZE + 1, page * PAGE_SIZE), page));
                render(req, res, "users", "Manage customers");
                break;
            case "/admin/transactions":
                loadHistory(req, true);
                render(req, res, "history", "All transactions");
                break;
            default:
                res.sendError(405);
        }
    }

    private void loadTransfer(HttpServletRequest req) throws SQLException {
        req.setAttribute("account", dao.account(userId(req)));
        req.setAttribute("beneficiaries", dao.beneficiaries(userId(req)));
    }

    private void loadHistory(HttpServletRequest req, boolean admin) throws SQLException {
        int page = page(req);
        long accountId = admin ? 0 : accountId(dao.account(userId(req)));
        req.setAttribute("transactions", paginate(req, dao.history(accountId, admin, PAGE_SIZE + 1, page * PAGE_SIZE), page));
    }

    private static int page(HttpServletRequest req) {
        String raw = req.getParameter("page");
        return raw != null && raw.matches("[0-9]{1,6}") ? Integer.parseInt(raw) : 0;
    }

    private static <T> List<T> paginate(HttpServletRequest req, List<T> rows, int page) {
        req.setAttribute("page", page);
        req.setAttribute("hasNext", rows.size() > PAGE_SIZE && page < 999999);
        return rows.subList(0, Math.min(rows.size(), PAGE_SIZE));
    }

    private static long accountId(Map<String, Object> account) {
        return ((Number) account.get("id")).longValue();
    }

    private static long userId(HttpServletRequest req) {
        return (Long) req.getSession().getAttribute("userId");
    }

    private static long positiveId(HttpServletRequest req, String field) {
        String value = req.getParameter(field);
        if (value == null || !value.matches("[1-9][0-9]{0,17}")) {
            throw new IllegalArgumentException("Choose a valid item.");
        }
        return Long.parseLong(value);
    }

    private static String required(HttpServletRequest req, String field, String label, int length) {
        return required(req, field, label, length, true);
    }

    private static String required(HttpServletRequest req, String field, String label, int length, boolean trim) {
        String value = req.getParameter(field);
        if (value != null && trim) value = value.trim();
        if (value == null || value.isBlank() || value.length() > length) {
            throw new IllegalArgumentException(label + " is required and must be at most " + length + " characters.");
        }
        return value;
    }

    private static String email(HttpServletRequest req) {
        String email = required(req, "email", "Email", 150).toLowerCase(Locale.ROOT);
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        return email;
    }

    private static boolean alreadySignedIn(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Map<?, ?> viewer = (Map<?, ?>) req.getAttribute("viewer");
        if (viewer == null) return false;
        redirect(req, res, dashboard(viewer));
        return true;
    }

    private static String dashboard(Map<?, ?> user) {
        return "ADMIN".equals(user.get("role")) ? "/admin/dashboard" : "/customer/dashboard";
    }

    private static void flash(HttpServletRequest req, String message) {
        req.getSession().setAttribute("flash", message);
    }

    private static void redirect(HttpServletRequest req, HttpServletResponse res, String path) throws IOException {
        res.sendRedirect(req.getContextPath() + path);
    }

    private static void render(HttpServletRequest req, HttpServletResponse res, String view, String title)
            throws IOException, ServletException {
        req.setAttribute("view", view);
        req.setAttribute("title", title);
        HttpSession session = req.getSession();
        req.setAttribute("notice", session.getAttribute("flash"));
        session.removeAttribute("flash");
        req.getRequestDispatcher("/WEB-INF/wallet.jsp").forward(req, res);
    }
}
