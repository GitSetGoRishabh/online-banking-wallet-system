<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" isErrorPage="true" %>
<!doctype html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Request unavailable · Campus Wallet</title>
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/wallet.css">
</head>
<body>
  <main class="shell">
    <section class="panel narrow">
      <h1>Request unavailable</h1>
      <p>The request could not be completed (HTTP ${requestScope['javax.servlet.error.status_code']}).</p>
      <a class="button" href="${pageContext.request.contextPath}/home">Return to Campus Wallet</a>
    </section>
  </main>
</body>
</html>
