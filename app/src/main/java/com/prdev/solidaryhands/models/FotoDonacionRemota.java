package com.prdev.solidaryhands.models;

import com.google.gson.annotations.SerializedName;

public class FotoDonacionRemota {
    @SerializedName("url_foto")
    private String url;
    @SerializedName("tipo_foto")
    private String tipo;

    public String getUrl() { return url; }
    public String getTipo() { return tipo; }
    public boolean tieneUrlSegura() { return url != null && url.startsWith("https://"); }
}
