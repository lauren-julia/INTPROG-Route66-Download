package com.usc.route66;

import com.google.gson.annotations.SerializedName;

/**
 * Response body from POST /chat.
 */
public class ChatResponse {

    @SerializedName("reply")
    public String reply;

    @SerializedName("provider")
    public String provider;

    @SerializedName("error")
    public String error;
}
