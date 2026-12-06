const express = require("express");
const OpenAI = require("openai");
const { GoogleGenAI } = require('@google/genai');
const router = express.Router();

const ai = new GoogleGenAI({ apiKey: process.env.GEMINI_API_KEY });
const hfClient = new OpenAI({
  baseURL: "https://router.huggingface.co/v1",
  apiKey: process.env.HF_TOKEN
});

router.post("/chat", async (req, res) => {
  // 1. Destructure and validate input parameters
  const { message, user_location = {}, context_stations = [] } = req.body;

  if (!message) {
    return res.status(400).json({ error: "Message required" });
  }

  // 2. Filter Station Context
  const validStations = context_stations.filter(s => {
    return s.fuels &&
           s.fuels.length > 0 &&
           s.fuels.some(f => f.price !== undefined && f.price !== null && f.price > 0 && f.price !== "");
  });

  // Take up to 15 nearest stations passed from Android to feed into the AI's data set
  const nearestStationsPool = validStations.slice(0, 15);

    const stationsContext = nearestStationsPool.map(s => {
      const fuelInfo = s.fuels && s.fuels.length > 0
        ? s.fuels.map(f => `${f.type || 'Fuel'}: ₱${f.price || f.current_price || 'N/A'}`).join(", ")
        : "Price unavailable";
      return `- ${s.name} (Company: ${s.company}): ${s.distance_km}km away. Prices: [${fuelInfo}]`;
    }).join("\n");

  // 3. Construct Final Prompt with strict Output Constraints
  const fullPrompt = `
    User Location: Lat ${user_location.lat || 'Unknown'}, Lng ${user_location.lng || 'Unknown'}

    Available Data Layer (15 Nearest Stations sorted by distance):
    ${stationsContext}

    User Question: ${message}

    CRITICAL INSTRUCTIONS:
    1. Evaluate the complete list of 15 stations provided above.
    2. Based strictly on what the user is requesting:
       - If they ask for the "cheapest", sort the options by fuel price ascending and recommend only the top 5 cheapest.
       - If they ask for the "nearest", pick only the top 5 closest stations by distance.
       - If it is a generic greeting or question, present a diverse overview of up to 5 nearby options.
    3. PRIVACY & FORMATTING CONSTRAINT:
       - DO NOT ever include, mention, or print the raw coordinates (Latitude/Longitude) in your response.
       - Focus entirely on delivering the final gas station suggestions.
    4. Maximum limit: Never display or list more than 5 distinct gas stations in your final reply.
    5. Format your response cleanly using bullet points. For each station, strictly include only:
         - Station Name & Company
         - Distance (in km)
         - Fuel Types and Prices (formatted in ₱)
  `;

  // --- PRIMARY PIPELINE: GOOGLE GEMINI ---
  try {
    console.log("Attempting primary generation via Gemini...");

    const geminiModel = ai.getGenerativeModel({ model: "gemini-2.5-flash" });
    const geminiResult = await geminiModel.generateContent({
      contents: [{ role: 'user', parts: [{ text: fullPrompt }] }]
    });

    const geminiResponse = geminiResult.response;
    const candidate = geminiResponse.candidates?.[0];

    // Explicit check for safety blocks or structural errors before returning
    if (!candidate || candidate.finishReason === 'SAFETY' || candidate.finishReason === 'OTHER') {
      throw new Error(`Gemini generation failed or blocked. Reason: ${candidate?.finishReason}`);
    }

    const replyText = geminiResponse.text;
    if (!replyText) {
      throw new Error("Gemini returned an empty text string.");
    }

    // Success response
    return res.json({ reply: replyText, provider: "gemini" });

  } catch (geminiError) {
    console.error("PRIMARY PIPELINE FAILED:", geminiError.message);
    console.log("Triggering secondary pipeline fallback to Hugging Face...");

    // --- FALLBACK PIPELINE WITH AUTO-RETRY ON 503 LOADING ---
    let retries = 5;
    let delay = 3000; // Wait 3 seconds between retries

    while (retries > 0) {
      try {
        const hfCompletion = await hfClient.chat.completions.create({
          model: "meta-llama/Meta-Llama-3-8B-Instruct",
          messages: [
            {
              role: "system",
              content: "You are a helpful assistant specialized in locating gas stations and comparing fuel costs."
            },
            { role: "user", content: fullPrompt }
          ],
          max_tokens: 500,
          temperature: 0.2
        });

        const hfReplyText = hfCompletion.choices?.[0]?.message?.content;

        if (!hfReplyText) {
          throw new Error("Hugging Face returned an empty response.");
        }

        return res.json({ reply: hfReplyText, provider: "huggingface" });

      } catch (hfError) {
        const hfErrorMessage = hfError.message ? hfError.message.toLowerCase() : "";
        console.error(`Hugging Face attempt failed (Retries left: ${retries - 1}):`, hfError.message);

        // Check if the error is a Hugging Face 503 model-loading state
        if (hfErrorMessage.includes("503") || hfErrorMessage.includes("loading")) {
          console.warn(`Hugging Face model is sleeping. Retries remaining: ${retries - 1}. Waiting ${delay/1000}s...`);
          retries--;

          if (retries === 0) {
            return res.status(503).json({ error: "The backup AI engine timed out while waking up. Please try again." });
          }

          // Asynchronously sleep before the next loop iteration
          await new Promise(resolve => setTimeout(resolve, delay));
          continue;
        }

        // Map out regular alternative API errors instantly without looping
        if (hfErrorMessage.includes("404")) {
            return res.status(404).json({ error: "Fallback error: Model name not found on Hugging Face." });
        }
        if (hfErrorMessage.includes("429")) {
            return res.status(429).json({ error: "Both AI systems overloaded. Please wait and try again." });
        }

        return res.status(500).json({ error: "Critical Error: Fallback engine failed.", details: hfError.message });
      }
    }
  }
});

module.exports = router;
