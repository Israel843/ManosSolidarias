package com.prdev.solidaryhands.models;

import com.google.gson.annotations.SerializedName;

public class NotificacionDonacion {
    @SerializedName("id")
    private long id;
    @SerializedName("donacion_id")
    private long donacionId;
    @SerializedName("evento")
    private String evento;
    @SerializedName("fecha")
    private String fecha;
    @SerializedName("leida")
    private boolean leida;
    @SerializedName("donacion")
    private Solicitud solicitud;

    public long getId() { return id; }
    public long getDonacionId() { return donacionId; }
    public String getEvento() { return evento; }
    public String getFecha() { return fecha; }
    public boolean isLeida() { return leida; }
    public String getObjeto() { return solicitud == null || solicitud.objeto == null ? "" : solicitud.objeto; }

    private static class Solicitud {
        @SerializedName("tipo_objeto")
        private String objeto;
    }
}
