const express = require("express");
const { ObjectId } = require("mongodb");
const { connectDB } = require("../dbConn");
const { requireAuth } = require("../middleware/requireAuth");
const router = express.Router();

router.post("/add-fuel", requireAuth, async (req, res) => {
  try {
    if (req.user.role !== "user") {
      return res.status(403).json({ message: "Access denied" });
    }

    const { brand, type, price } = req.body;

    // ===== VALIDATION =====
    if (!brand || !type || price == null) {
      return res.status(400).json({ message: "Missing fields" });
    }

    if (isNaN(price)) {
      return res.status(400).json({ message: "Invalid price" });
    }

    const db = await connectDB();
    const stationId = new ObjectId(req.user.assigned_station);

    const fuels = db.collection("fuels");

    // ===== PREVENT DUPLICATE BRAND+TYPE =====
    const existing = await fuels.findOne({
      station_id: stationId,
      brand: brand.trim(),
      fuel_type: type.trim(),
      is_active: true
    });

    if (existing) {
      return res.status(409).json({
        message: `Fuel already exists: ${brand} ${type}`
      });
    }

    // ===== CREATE FUEL =====
    const fuelResult = await fuels.insertOne({
      station_id: stationId,
      brand: brand.trim(),             // e.g. "V-Power"
      fuel_type: type.trim(),          // e.g. "Gasoline"
      current_price: Number(price),
      is_active: true,
      created_at: new Date(),
      updated_at: new Date()
    });

    // ===== PRICE HISTORY =====
    await db.collection("price_history").insertOne({
      station_id: stationId,
      fuel_id: fuelResult.insertedId,
      brand: brand.trim(),
      fuel_type: type.trim(),
      price: Number(price),
      changed_at: new Date()
    });

    res.json({
      message: "Fuel created successfully",
      fuel_id: fuelResult.insertedId
    });

  } catch (err) {
    console.error("ADD FUEL ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

router.post("/update-fuel", requireAuth, async (req, res) => {
  try {
    if (req.user.role !== "user") {
      return res.status(403).json({ message: "Access denied" });
    }

    const { fuel_id, price } = req.body;

    if (!fuel_id || price == null) {
      return res.status(400).json({ message: "Missing fields" });
    }

    const db = await connectDB();
    const stationId = new ObjectId(req.user.assigned_station);

    const fuel = await db.collection("fuels").findOne({
      _id: new ObjectId(fuel_id),
      station_id: stationId
    });

    if (!fuel) {
      return res.status(404).json({ message: "Fuel not found or not yours" });
    }

    // insert new price (history-based system)
    await db.collection("price_history").insertOne({
      station_id: stationId,
      fuel_id: fuel._id,
      brand: fuel.brand,
      fuel_type: fuel.fuel_type,
      price: Number(price),
      changed_at: new Date()
    });

    // update timestamp only
    await db.collection("fuels").updateOne(
      { _id: fuel._id },
      {
        $set: {
          current_price: Number(price),
          updated_at: new Date()
        }
      }
    );

    res.json({ message: "Fuel price updated" });

  } catch (err) {
    console.error("UPDATE FUEL ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

router.get("/app/history", requireAuth, async (req, res) => {
  try {

    const db = await connectDB();

    if (!req.user?.assigned_station) {
      return res.status(400).json({
        message: "Missing assigned_station in token"
      });
    }

    const stationId = new ObjectId(req.user.assigned_station);

    const history = await db.collection("price_history")
      .find({ station_id: stationId })
      .sort({ changed_at: -1 })
      .limit(200)
      .toArray();

    res.json(history);

  } catch (err) {
    console.error("HISTORY ERROR:", err);

    res.status(500).json({
      message: "Server error"
    });
  }
});

router.get("/app/stations/:id/fuels", async (req, res) => {
  try {
    const db = await connectDB();

    const stationId = new ObjectId(req.params.id);

    const fuels = await db.collection("fuels").find({
      station_id: stationId,
      is_active: true
    }).toArray();

    const fuelIds = fuels.map(f => f._id);

    const priceData = await db.collection("price_history").aggregate([
      { $match: { fuel_id: { $in: fuelIds } } },
      { $sort: { changed_at: -1 } },
      {
        $group: {
          _id: "$fuel_id",
          latestPrice: { $first: "$price" },
          lastUpdated: { $first: "$changed_at" }
        }
      }
    ]).toArray();

    const priceMap = {};
    priceData.forEach(p => {
      priceMap[p._id.toString()] = p;
    });

    const result = fuels.map(f => {
      const p = priceMap[f._id.toString()] || {};
      return {
        _id: f._id,
        brand: f.brand,
        type: f.fuel_type,
        price: p.latestPrice ?? f.current_price,
        updated_at: p.lastUpdated ?? f.updated_at
      };
    });

    res.json(result);

  } catch (err) {
    console.error("STATION FUELS ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

router.get("/app/fuels/:id/history", async (req, res) => {
  try {
    const db = await connectDB();

    const history = await db.collection("price_history")
      .find({ fuel_id: new ObjectId(req.params.id) })
      .sort({ changed_at: -1 })
      .toArray();

    res.json(history);

  } catch (err) {
    console.error("FUEL HISTORY ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

router.get("/app/notifications/latest", async (req, res) => {
  try {
    const db = await connectDB();

    const latestHistory = await db.collection("price_history")
      .find().sort({ changed_at: -1 }).limit(100).toArray();

    const stationIds = [...new Set(latestHistory.map(h => h.station_id))];

    const stations = await db.collection("gas_stations")
      .find({ _id: { $in: stationIds } }).toArray();

    const stationMap = new Map(stations.map(s => [s._id.toString(), s]));

    const notifications = [];
    for (let entry of latestHistory) {
      if (notifications.length >= 20) break;

      const station = stationMap.get(entry.station_id.toString());

      const previousEntry = await db.collection("price_history").find({
        fuel_id: entry.fuel_id,
        changed_at: { $lt: entry.changed_at }
      }).sort({ changed_at: -1 }).limit(1).toArray();

      if (station && previousEntry.length > 0) {
        if (previousEntry[0].price === entry.price) continue;

        notifications.push({
          _id: entry._id,
          station_name: station.station_name,
          company: station.company || entry.brand,
          address: station.address,
          fuel_type: entry.fuel_type,
          brand: entry.brand,
          old_price: previousEntry[0].price,
          new_price: entry.price,
          updated_at: entry.changed_at,
          lat: station.location?.coordinates?.[1] || 0,
          lng: station.location?.coordinates?.[0] || 0
        });
      }
    }
    res.json(notifications);
  } catch (err) {
    console.error("NOTIFICATIONS ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

router.get("/fuel-options", async (req, res) => {
  try {
    const { company, fuel_type } = req.query;

    if (!company || !fuel_type) {
      return res.status(400).json({
        message: "company and fuel_type are required"
      });
    }

    const db = await connectDB();

    const result = await db.collection("fuel_catalog").findOne({
      company,
      fuel_type,
      is_active: true
    });

    if (!result) {
      return res.json([]);
    }

    res.json(result.brands);

  } catch (err) {
    console.error("FUEL OPTIONS ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

module.exports = router;
