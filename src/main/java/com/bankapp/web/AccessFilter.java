package com.bankapp.web;

import com.bankapp.dao.WalletDao;
import com.bankapp.util.Passwords;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;
import javax.servlet.*;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.*;

@WebFilter("/*")
public final class AccessFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        req.setCharacterEncoding("UTF-8");
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("Referrer-Policy", "no-referrer");
        res.setHeader("Content-Security-Policy",
                "default-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'");

        String path = req.getServletPath();
        if (path.startsWith("/assets/")) {
            chain.doFilter(req, res);
            return;
        }
        res.setHeader("Cache-Control", "no-store");
        HttpSession session = req.getSession();
        if (session.getAttribute("csrf") == null) {
            synchronized (session) {
                if (session.getAttribute("csrf") == null) {
                    session.setAttribute("csrf", Passwords.randomHex(32));
                }
            }
        }
        if ("POST".equals(req.getMethod()) && !session.getAttribute("csrf").equals(req.getParameter("csrf"))) {
            res.sendError(403, "Refresh the page and try again.");
            return;
        }

        Long id = (Long) session.getAttribute("userId");
        if (id != null) {
            WalletDao dao = (WalletDao) req.getServletContext().getAttribute("walletDao");
            try {
                Map<String, Object> user = dao.user(id);
                if ("ACTIVE".equals(user.get("status"))) {
                    req.setAttribute("viewer", user);
                } else {
                    session.invalidate();
                    res.sendRedirect(req.getContextPath() + "/login");
                    return;
                }
            } catch (SQLException e) {
                throw new ServletException("Could not check session", e);
            }
        }
        if (path.startsWith("/customer/") || path.startsWith("/admin/") || path.equals("/logout")) {
            if (req.getAttribute("viewer") == null) {
                res.sendRedirect(req.getContextPath() + "/login");
                return;
            }
            Map<?, ?> viewer = (Map<?, ?>) req.getAttribute("viewer");
            if ((path.startsWith("/admin/") && !"ADMIN".equals(viewer.get("role"))) ||
                    (path.startsWith("/customer/") && !"CUSTOMER".equals(viewer.get("role")))) {
                res.sendError(403, "Your role cannot open that page.");
                return;
            }
        }
        chain.doFilter(req, res);
    }
}
