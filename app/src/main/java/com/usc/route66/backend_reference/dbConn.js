const { MongoClient } = require("mongodb");

const uri = process.env.MONGO_URI;
const client = new MongoClient(uri);

let db;

async function connectDB() {
  if (!db) {
    await client.connect();
    db = client.db("s07504009_route66");

    console.log("MongoDB connected");

    await db.collection("users").createIndex(
      { username: 1 },
      { unique: true }
    );

    await db.collection("users").createIndex(
      { assigned_station: 1 }
    );

    await db.collection("gas_stations").createIndex(
      { station_name: 1 }
    );

    await db.collection("gas_stations").createIndex(
      { location: "2dsphere" }
    );

    await db.collection("price_history").createIndex(
      { station_id: 1 }
    );

    await db.collection("price_history").createIndex(
      { fuel_type: 1 }
    );

    await db.collection("price_history").createIndex(
      { changed_at: -1 }
    );

    await db.collection("price_history").createIndex(
      { station_id: 1, fuel_type: 1, brand: 1 }
    );

    await db.collection("gas_stations").createIndex({
      company: 1,
      station_name: 1
    });

    await db.collection("fuel_catalog").createIndex({
      company: 1,
      fuel_type: 1
    });

    console.log("Indexes ensured");
  }
  return db;
}

module.exports = { connectDB };