package com.prdev.solidaryhands.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

/** Fila de la tabla fotos_donacion (una fotografía que subió el donante). */
public class FotoDonacion implements Serializable {
    public static final String FRONTAL = "FRONTAL";
    public static final String TRASERA = "TRASERA";
    public static final String DETALLE = "DETALLE";
    public static final String EXTRA = "EXTRA";

    @SerializedName("id")
    private Long id;

    @SerializedName("donacion_id")
    private Long donacionId;

    @SerializedName("url_foto")
    private String urlFoto;

    @SerializedName("tipo_foto")
    private String tipoFoto;

    public FotoDonacion() {}

    public FotoDonacion(Long donacionId, String urlFoto, String tipoFoto) {
        this.donacionId = donacionId;
        this.urlFoto = urlFoto;
        this.tipoFoto = tipoFoto;
    }

    public Long getId() { return id; }
    public Long getDonacionId() { return donacionId; }
    public String getUrlFoto() { return urlFoto != null ? urlFoto : ""; }
    public String getTipoFoto() { return tipoFoto != null ? tipoFoto : EXTRA; }

    /** Orden en el que se muestran las fotos: frente, atrás, etiqueta, extra. */
    public int getOrden() {
        switch (getTipoFoto()) {
            case FRONTAL: return 0;
            case TRASERA: return 1;
            case DETALLE: return 2;
            default: return 3;
        }
    }

    public String getEtiqueta() {
        switch (getTipoFoto()) {
            case FRONTAL: return "Frente";
            case TRASERA: return "Atrás";
            case DETALLE: return "Etiqueta";
            default: return "Extra";
        }
    }
}
