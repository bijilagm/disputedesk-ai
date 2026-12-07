const express = require("express");
const path = require("path");

const app = express();
const port = process.env.PORT || 3000;
const backendUrl = process.env.BACKEND_URL || "http://localhost:8080";

app.use(express.json());
app.use(express.static(path.join(__dirname, "public")));

app.post("/api/disputes", async (req, res) => {
  let backendResponse;

  try {
    backendResponse = await fetch(`${backendUrl}/api/disputes`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(req.body),
    });
  } catch {
    return res.status(503).json({ error: "Backend service unavailable" });
  }

  const responseBody = await backendResponse.json();
  return res.status(backendResponse.status).json(responseBody);
});

app.get("/api/customers/:customerId/transactions", async (req, res) => {
  let backendResponse;

  try {
    backendResponse = await fetch(
      `${backendUrl}/api/customers/${encodeURIComponent(req.params.customerId)}/transactions`
    );
  } catch {
    return res.status(503).json({ error: "Backend service unavailable" });
  }

  const responseBody = await backendResponse.json();
  return res.status(backendResponse.status).json(responseBody);
});

app.listen(port, () => {
  console.log(`DisputeDesk AI is listening on port ${port}`);
});
