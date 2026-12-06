require("dotenv").config();

const express = require("express");
const cors = require("cors");
const app = express();

app.use(cors({
  origin: [
    "https://route66.dcism.org",
    "https://route66manager.dcism.org"
  ],
  methods: ["GET", "POST", "OPTIONS"]
}));

app.use(express.json({ limit: '10mb' }));
app.use(express.urlencoded({ limit: '10mb', extended: true }));

app.use("/", require("./routes/authRoutes"));
app.use("/", require("./routes/stationRoutes"));
app.use("/", require("./routes/fuelRoutes"));
app.use("/", require("./routes/chatRoutes"));

const PORT = process.env.PORT || 20322;

app.listen(PORT, () => {
  console.log(`Server running on port ${PORT}`);
});
