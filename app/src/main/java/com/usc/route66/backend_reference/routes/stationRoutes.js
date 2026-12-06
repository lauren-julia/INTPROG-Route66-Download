const express = require("express");
const bcrypt = require("bcryptjs");
const { ObjectId } = require("mongodb");
const { connectDB } = require("../dbConn");
const { requireAuth } = require("../middleware/requireAuth");

function validateStationInput(data) {
  const {
    station_name,
    company,
    street,
    city,
    province,
    lat,
    lng,
    username,
    password
  } = data;

  if (
    !station_name ||
    !company ||
    !street ||
    !city ||
    !province ||
    !username ||
    !password
  ) {
    return "Missing required fields";
  }

  if (isNaN(lat) || isNaN(lng)) {
    return "Invalid coordinates";
  }

  return null;
}
const router = express.Router();

router.get("/map/stations-near", async (req, res) => {
  const { lat, lng, radius = 5000 } = req.query;

  if (isNaN(lat) || isNaN(lng)) {
    return res.status(400).json({ message: "Invalid coordinates" });
  }

  try {
    const db = await connectDB();

    const stations = await db.collection("gas_stations").aggregate([
      {
        $geoNear: {
          near: {
            type: "Point",
            coordinates: [parseFloat(lng), parseFloat(lat)]
          },
          distanceField: "distance",
          maxDistance: parseInt(radius),
          spherical: true,
          query: { is_active: true }
        }
      },
      {
        $lookup: {
          from: "fuels",
          localField: "_id",
          foreignField: "station_id",
          as: "fuels"
        }
      },
      {
        $project: {
          _id: 1,
          station_name: 1,
          company: 1,
          location: 1,
          address: 1,
          distance: 1,
          fuels: {
            $filter: {
              input: {
                $map: {
                  input: "$fuels",
                  as: "f",
                  in: {
                    brand: "$$f.brand",
                    fuel_type: "$$f.fuel_type",
                    current_price: "$$f.current_price",
                    is_active: "$$f.is_active"
                  }
                }
              },
              as: "fuel",
              cond: { $eq: ["$$fuel.is_active", true] }
            }
          }
        }
      }
    ]).toArray();

    res.json(stations);

  } catch (err) {
    console.error("MAP ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

router.get("/app/stations", async (req, res) => {
  try {
    const db = await connectDB();
    const { city, fuel_type, max_price } = req.query;

    let stationMatch = { is_active: true };

    if (city) {
      stationMatch["address.city"] = {
        $regex: city,
        $options: "i"
      };
    }

    const stations = await db.collection("gas_stations").aggregate([
      { $match: stationMatch },

      {
        $lookup: {
          from: "fuels",
          localField: "_id",
          foreignField: "station_id",
          as: "fuels"
        }
      },

      {
        $project: {
          _id: 1,
          station_name: 1,
          company: 1,
          location: 1,
          address: 1,
          fuels: {
            $filter: {
              input: {
                $map: {
                  input: "$fuels",
                  as: "f",
                  in: {
                    brand: "$$f.brand",
                    type: "$$f.fuel_type",
                    price: "$$f.current_price",
                    is_active: "$$f.is_active"
                  }
                }
              },
              as: "fuel",
              cond: {
                $and: [
                  { $eq: ["$$fuel.is_active", true] },
                  ...(fuel_type ? [{ $eq: ["$$fuel.type", fuel_type] }] : []),
                  ...(max_price ? [{ $lte: ["$$fuel.price", Number(max_price)] }] : [])
                ]
              }
            }
          }
        }
      },

      {
        $match: {
          "fuels.0": { $exists: true } // remove empty fuel stations
        }
      }

    ]).toArray();

    res.json(stations);

  } catch (err) {
    console.error("APP STATIONS ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

router.get("/app/cheapest", async (req, res) => {
  const { fuel_type } = req.query;

  try {
    const db = await connectDB();

    const result = await db.collection("fuels").aggregate([
      {
        $match: {
          is_active: true,
          ...(fuel_type && { fuel_type })
        }
      },
      {
        $sort: { current_price: 1 }
      },
      {
        $limit: 10
      },
      {
        $lookup: {
          from: "gas_stations",
          localField: "station_id",
          foreignField: "_id",
          as: "station"
        }
      },
      {
        $unwind: "$station"
      },
      {
        $project: {
          brand: 1,
          fuel_type: 1,
          price: "$current_price",
          station_name: "$station.station_name",
          company: "$station.company",
          location: "$station.location"
        }
      }
    ]).toArray();

    res.json(result);

  } catch (err) {
    console.error("CHEAPEST ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

router.get("/app/fuels-nearby", async (req, res) => {
  const { lat, lng, fuel_type, radius = 5000 } = req.query;

  if (isNaN(lat) || isNaN(lng)) {
    return res.status(400).json({ message: "Invalid coordinates" });
  }

  try {
    const db = await connectDB();

    const results = await db.collection("gas_stations").aggregate([

      // MUST BE FIRST
      {
        $geoNear: {
          near: {
            type: "Point",
            coordinates: [parseFloat(lng), parseFloat(lat)]
          },
          distanceField: "distance",
          maxDistance: parseInt(radius),
          spherical: true,
          query: { is_active: true }
        }
      },

      // JOIN FUELS
      {
        $lookup: {
          from: "fuels",
          localField: "_id",
          foreignField: "station_id",
          as: "fuels"
        }
      },

      // FLATTEN FUELS
      { $unwind: "$fuels" },

      // FILTER FUELS
      {
        $match: {
          "fuels.is_active": true,
          ...(fuel_type && { "fuels.fuel_type": fuel_type })
        }
      },

      // FORMAT OUTPUT
      {
        $project: {
          brand: "$fuels.brand",
          fuel_type: "$fuels.fuel_type",
          price: "$fuels.current_price",

          station_name: "$station.station_name",
          company: "$station.company",
          location: "$station.location",
          distance: 1
        }
      },

      // SORT BY PRICE
      {
        $sort: { price: 1 }
      }

    ]).toArray();

    res.json(results);

  } catch (err) {
    console.error("FUELS NEARBY ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

router.get("/data", requireAuth, async (req, res) => {
  try {
    const db = await connectDB();
    const user = req.user;

    if (!user.assigned_station) return res.json([]);

    const stationId = new ObjectId(user.assigned_station);

    const station = await db.collection("gas_stations").findOne({
      _id: stationId
    });

    if (!station) return res.json([]);

    // GET FUELS
    const fuels = await db.collection("fuels").find({
      station_id: stationId,
      is_active: true
    }).toArray();

    if (!fuels.length) {
      return res.json([{
        ...station,
        fuels: []
      }]);
    }

    const fuelIds = fuels.map(f => f._id);

    // GET LATEST PRICE + TIME
    const priceData = await db.collection("price_history").aggregate([
      {
        $match: {
          fuel_id: { $in: fuelIds }
        }
      },
      {
        $sort: { changed_at: -1 }
      },
      {
        $group: {
          _id: "$fuel_id",
          latestPrice: { $first: "$price" },
          lastUpdated: { $first: "$changed_at" }
        }
      }
    ]).toArray();

    // MAP PRICE + TIME
    const priceMap = {};
    priceData.forEach(p => {
      priceMap[p._id.toString()] = {
        price: p.latestPrice,
        updated_at: p.lastUpdated
      };
    });

    // ATTACH TO FUELS
    const fuelsWithPrice = fuels.map(f => {
      const data = priceMap[f._id.toString()] || {};

      return {
        _id: f._id,
        brand: f.brand,
        type: f.fuel_type,

        // price fallback safety
        price: data.price ?? f.current_price ?? 0,

        // 🔥 correct last updated
        updated_at: data.updated_at ?? f.updated_at ?? f.created_at
      };
    });

    // RESPONSE
    res.json([{
      ...station,
      fuels: fuelsWithPrice
    }]);

  } catch (err) {
    console.error("DATA ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

router.post("/add-station", requireAuth, async (req, res) => {
  try {
    if (req.user.role !== "admin") {
      return res.status(403).json({ message: "Access denied" });
    }

    const error = validateStationInput(req.body);
    if (error) {
      return res.status(400).json({ message: error });
    }

    const {
      station_name,
      company,
      street,
      city,
      province,
      lat,
      lng,
      username,
      password,
      force
    } = req.body;

    const db = await connectDB();

    // DUPLICATE CHECK (CORE LOGIC)
    if (!force) {
      const nearby = await db.collection("gas_stations").findOne({
        company: { $regex: `^${company}$`, $options: "i" },
        location: {
          $near: {
            $geometry: {
              type: "Point",
              coordinates: [Number(lng), Number(lat)]
            },
            $maxDistance: 300
          }
        }
      });

      if (nearby) {
        return res.status(409).json({
          message: "Duplicate station detected near this location"
        });
      }
    }

    // CREATE STATION
    const stationResult = await db.collection("gas_stations").insertOne({
      station_name,
      company,
      address: { street, city, province },
      location: {
        type: "Point",
        coordinates: [Number(lng), Number(lat)],
      },
      services: [],
      is_active: true,
      created_at: new Date(),
      updated_at: new Date()
    });

    const hashedPassword = await bcrypt.hash(password, 10);

    await db.collection("users").insertOne({
      username,
      password: hashedPassword,
      role: "user",
      assigned_station: stationResult.insertedId,
      created_at: new Date()
    });

    res.json({ message: "Station created successfully" });

  } catch (err) {
    console.error("ADD STATION ERROR:", err);
    res.status(500).json({ message: "Server error" });
  }
});

module.exports = router;
