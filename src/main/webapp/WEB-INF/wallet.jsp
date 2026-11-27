<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<c:set var="base" value="${pageContext.request.contextPath}"/>
<fmt:setLocale value="en_IN"/>
<!doctype html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title><c:out value="${title}"/> · Campus Wallet</title>
  <link rel="stylesheet" href="${base}/assets/wallet.css">
</head>
<body>
<header class="header">
  <div class="shell nav">
    <a class="brand" href="${base}/home"><span class="brand-mark" aria-hidden="true">₹</span> Campus Wallet</a>
    <nav aria-label="Main navigation">
      <c:choose>
        <c:when test="${viewer.role == 'CUSTOMER'}">
          <a href="${base}/customer/dashboard">Wallet</a>
          <a href="${base}/customer/beneficiaries">Beneficiaries</a>
          <a href="${base}/customer/history">Activity</a>
          <a href="${base}/customer/profile">Profile</a>
        </c:when>
        <c:when test="${viewer.role == 'ADMIN'}">
          <a href="${base}/admin/dashboard">Overview</a>
          <a href="${base}/admin/users">Customers</a>
          <a href="${base}/admin/transactions">Transactions</a>
        </c:when>
        <c:otherwise>
          <a href="${base}/login">Sign in</a>
          <a class="button small" href="${base}/register">Create a wallet</a>
        </c:otherwise>
      </c:choose>
      <c:if test="${not empty viewer}">
        <form method="post" action="${base}/logout">
          <%@ include file="csrf.jspf" %>
          <button class="quiet small" type="submit">Sign out</button>
        </form>
      </c:if>
    </nav>
  </div>
</header>
<main class="shell">
  <c:if test="${not empty notice}"><p class="notice" role="status"><c:out value="${notice}"/></p></c:if>
  <c:if test="${not empty error}"><p class="notice danger" role="alert"><c:out value="${error}"/></p></c:if>
  <c:if test="${view != 'home'}"><h1><c:out value="${title}"/></h1></c:if>
  <c:choose>
    <c:when test="${view == 'home'}">
      <section class="hero">
        <div>
          <h1>Your online<br>banking wallet</h1>
          <p>Manage an INR balance, save beneficiaries, and send demo funds between wallets.</p>
          <div class="actions"><a class="button" href="${base}/register">Create a wallet</a>
          <a class="button quiet" href="${base}/login">Sign in</a></div>
        </div>
        <aside class="balance">
          <p>Opening demo balance</p>
          <strong>₹1,000.00</strong>
          <p>Available when you create a wallet</p>
        </aside>
      </section>
    </c:when>
    <c:when test="${view == 'login' || view == 'register'}">
      <section class="panel narrow">
        <form method="post" action="${base}/${view}" class="stack">
          <%@ include file="csrf.jspf" %>
          <c:if test="${view == 'register'}">
            <label>Full name<input name="name" required maxlength="100" autocomplete="name" value="${fn:escapeXml(param.name)}"></label>
          </c:if>
          <label>Email address<input type="email" name="email" required maxlength="150" autocomplete="email" value="${fn:escapeXml(param.email)}"></label>
          <label>Password<input type="password" name="password" required maxlength="128" autocomplete="${view == 'register' ? 'new-password' : 'current-password'}"
            <c:if test="${view == 'register'}">minlength="10" aria-describedby="password-hint"</c:if>></label>
          <c:if test="${view == 'register'}"><small id="password-hint">Use at least 10 characters.</small></c:if>
          <button type="submit"><c:out value="${title}"/></button>
        </form>
      </section>
    </c:when>
    <c:when test="${view == 'dashboard'}">
      <div class="grid">
        <section class="balance">
          <p>Available balance</p>
          <strong>₹<fmt:formatNumber value="${account.balance}" minFractionDigits="2" maxFractionDigits="2"/></strong>
          <p>Wallet <code><c:out value="${account.account_number}"/></code></p>
        </section>
        <section class="panel">
          <h2>Welcome, <c:out value="${viewer.name}"/></h2>
          <div class="actions">
            <a class="button" href="${base}/customer/transfer">Send money</a>
            <a class="button quiet" href="${base}/customer/account">Account details</a>
          </div>
        </section>
      </div>
      <div class="section-title"><h2>Recent activity</h2><a href="${base}/customer/history">View history</a></div>
      <%@ include file="transactions.jspf" %>
    </c:when>
    <c:when test="${view == 'account'}">
      <section class="panel narrow">
        <dl>
          <dt>Account holder</dt><dd><c:out value="${viewer.name}"/></dd>
          <dt>Wallet number</dt><dd><code><c:out value="${account.account_number}"/></code></dd>
          <dt>Status</dt><dd><c:out value="${account.status}"/></dd>
          <dt>Currency</dt><dd><c:out value="${account.currency}"/></dd>
          <dt>Available balance</dt><dd>₹<fmt:formatNumber value="${account.balance}" minFractionDigits="2" maxFractionDigits="2"/></dd>
        </dl>
      </section>
    </c:when>
    <c:when test="${view == 'profile'}">
      <section class="panel narrow">
        <form method="post" class="stack">
          <%@ include file="csrf.jspf" %>
          <label>Name<input name="name" value="${fn:escapeXml(viewer.name)}" required maxlength="100" autocomplete="name"></label>
          <label>Email address<input type="email" value="${fn:escapeXml(viewer.email)}" readonly></label>
          <button type="submit">Save profile</button>
        </form>
      </section>
    </c:when>
    <c:when test="${view == 'beneficiaries'}">
      <div class="grid">
        <section class="panel">
          <h2>Add a beneficiary</h2>
          <form method="post" class="stack">
            <%@ include file="csrf.jspf" %>
            <label>Nickname<input name="nickname" required maxlength="100"></label>
            <label>Recipient wallet number<input name="accountNumber" required minlength="16" maxlength="16" pattern="[0-9A-Fa-f]{16}"></label>
            <button type="submit">Add beneficiary</button>
          </form>
        </section>
        <section class="panel">
          <h2>Saved beneficiaries</h2>
          <c:if test="${empty beneficiaries}"><p class="muted">You have no saved beneficiaries.</p></c:if>
          <ul class="recipients">
            <c:forEach items="${beneficiaries}" var="b">
              <li>
                <div><strong><c:out value="${b.nickname}"/></strong><br><code><c:out value="${b.account_number}"/></code>
                  <c:if test="${b.status == 'BLOCKED'}"><small> · Blocked</small></c:if></div>
                <form method="post">
                  <%@ include file="csrf.jspf" %>
                  <input type="hidden" name="beneficiaryId" value="${b.id}">
                  <button class="quiet small" name="action" value="remove" type="submit">Remove</button>
                </form>
              </li>
            </c:forEach>
          </ul>
        </section>
      </div>
    </c:when>
    <c:when test="${view == 'transfer'}">
      <section class="panel narrow">
        <p>Available balance <strong>₹<fmt:formatNumber value="${account.balance}" minFractionDigits="2" maxFractionDigits="2"/></strong></p>
        <c:choose>
          <c:when test="${empty beneficiaries}"><p>Save a beneficiary before sending money.</p>
            <a class="button" href="${base}/customer/beneficiaries">Add a beneficiary</a>
          </c:when>
          <c:otherwise>
            <form method="post" action="${base}/customer/transfer" class="stack">
              <%@ include file="csrf.jspf" %>
              <label>Beneficiary<select name="beneficiaryId" required>
                <option value="">Select a saved beneficiary</option>
                <c:forEach var="b" items="${beneficiaries}">
                  <option value="${b.id}" <c:if test="${b.status == 'BLOCKED'}">disabled</c:if>>
                    <c:out value="${b.nickname}"/> · <c:out value="${b.account_number}"/>
                    <c:if test="${b.status == 'BLOCKED'}">(blocked)</c:if>
                  </option>
                </c:forEach>
              </select></label>
              <label>Amount in INR<input name="amount" type="text" required inputmode="decimal" maxlength="16" placeholder="0.00"></label>
              <button type="submit">Review transfer</button>
            </form>
          </c:otherwise>
        </c:choose>
      </section>
    </c:when>
    <c:when test="${view == 'confirm'}">
      <section class="panel narrow">
        <dl>
          <dt>Recipient</dt><dd><c:out value="${draft.recipient}"/></dd>
          <dt>Amount</dt><dd>₹<fmt:formatNumber value="${draft.amount}" minFractionDigits="2" maxFractionDigits="2"/></dd>
        </dl>
        <form class="actions" method="post">
          <%@ include file="csrf.jspf" %>
          <input type="hidden" name="reference" value="${draft.reference}">
          <button type="submit">Confirm transfer</button>
          <a class="button quiet" href="${base}/customer/transfer">Back</a>
        </form>
      </section>
    </c:when>
    <c:when test="${view == 'receipt'}">
      <section class="panel narrow">
        <h2><c:out value="${receipt.status == 'COMPLETED' ? 'Transfer completed' : 'Transfer declined'}"/></h2>
        <p><c:out value="${receipt.note}"/></p>
        <dl>
          <dt>Amount</dt><dd>₹<fmt:formatNumber value="${receipt.amount}" minFractionDigits="2" maxFractionDigits="2"/></dd>
          <dt>Recipient wallet</dt><dd><code><c:out value="${receipt.destination}"/></code></dd>
          <dt>Reference</dt><dd><code><c:out value="${receipt.reference_code}"/></code></dd>
          <dt>Recorded at</dt><dd><fmt:formatDate value="${receipt.created_at}" pattern="dd MMM yyyy, HH:mm:ss" timeZone="Asia/Kolkata"/> IST</dd>
        </dl>
        <a class="button" href="${base}/customer/history">View transaction history</a>
      </section>
    </c:when>
    <c:when test="${view == 'history'}">
      <%@ include file="transactions.jspf" %>
      <%@ include file="pagination.jspf" %>
    </c:when>
    <c:when test="${view == 'admin'}">
      <div class="metrics">
        <a href="${base}/admin/users" class="panel"><span>Customers</span><strong><c:out value="${totals.customers}"/></strong></a>
        <div class="panel"><span>Wallets</span><strong><c:out value="${totals.wallets}"/></strong></div>
        <a href="${base}/admin/transactions" class="panel"><span>Transfer attempts</span><strong><c:out value="${totals.transfers}"/></strong></a>
      </div>
      <div class="section-title"><h2>Recent activity</h2><a href="${base}/admin/transactions">View all</a></div>
      <%@ include file="transactions.jspf" %>
    </c:when>
    <c:when test="${view == 'users'}">
      <div class="table-box">
        <table>
          <thead><tr><th scope="col">Customer</th><th scope="col">Wallet</th><th scope="col">Balance</th><th scope="col">Status</th><th scope="col">Action</th></tr></thead>
          <tbody>
            <c:forEach var="customer" items="${customers}">
              <tr>
                <td><strong><c:out value="${customer.name}"/></strong><br><small><c:out value="${customer.email}"/></small></td>
                <td><code><c:out value="${customer.account_number}"/></code></td>
                <td>₹<fmt:formatNumber value="${customer.balance}" minFractionDigits="2" maxFractionDigits="2"/></td>
                <td><span class="status ${customer.status == 'ACTIVE' ? 'good' : 'bad'}"><c:out value="${customer.status}"/></span></td>
                <td><form method="post">
                  <%@ include file="csrf.jspf" %>
                  <input type="hidden" name="userId" value="${customer.id}">
                  <button class="quiet small" type="submit" name="action" value="${customer.status == 'ACTIVE' ? 'block' : 'unblock'}">
                    ${customer.status == 'ACTIVE' ? 'Block' : 'Unblock'}
                  </button>
                </form></td>
              </tr>
            </c:forEach>
            <c:if test="${empty customers}"><tr><td colspan="5">No customers on this page.</td></tr></c:if>
          </tbody>
        </table>
      </div>
      <%@ include file="pagination.jspf" %>
    </c:when>
    <c:when test="${view == 'help'}">
      <section class="panel narrow">
        <ol>
          <li>Create and sign in to a customer wallet.</li>
          <li>Ask another customer for the wallet number shown in their account details.</li>
          <li>Save the number under Beneficiaries.</li>
          <li>Enter an amount under Send money, review the recipient and amount, and confirm.</li>
          <li>Use Activity to look up your transfer status and reference number.</li>
        </ol>
      </section>
    </c:when>
    <c:when test="${view == 'about'}">
      <section class="panel narrow">
        <p>Campus Wallet is an Advanced Java Programming project for a simulated online banking system. It uses Servlets, JSP, JSTL and JDBC to model customer wallets, transfers and administrator oversight.</p>
        <p>All balances and transfers are simulated.</p>
      </section>
    </c:when>
  </c:choose>
</main>
<footer class="shell footer"><span>Campus Wallet · Academic simulation</span><div><a href="${base}/help">Help</a><a href="${base}/about">About</a></div></footer>
</body>
</html>
