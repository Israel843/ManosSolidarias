package com.prdev.solidaryhands.models;

public final class EstadoDonacion {
    public static final String BORRADOR = "Borrador";
    public static final String ENVIADA = "Enviada";
    public static final String GUARDADA_LOCAL = "Guardada";
    public static final String EN_REVISION = "En revisión";
    public static final String ACEPTADA = "Aceptada";
    public static final String RECHAZADA = "Rechazada";
    public static final String RECIBIDA = "Recibida";

    public static String desdeCodigo(String valor) {
        if (valor == null) return ENVIADA;
        switch (valor) {
            case "BORRADOR": return BORRADOR;
            case "ENVIADA": return ENVIADA;
            case "EN_REVISION": return EN_REVISION;
            case "ACEPTADA": return ACEPTADA;
            case "RECHAZADA": return RECHAZADA;
            case "RECIBIDA": return RECIBIDA;
            default: return valor;
        }
    }

    public static String codigo(String estado) {
        switch (estado) {
            case BORRADOR: return "BORRADOR";
            case ENVIADA: return "ENVIADA";
            case EN_REVISION: return "EN_REVISION";
            case ACEPTADA: return "ACEPTADA";
            case RECHAZADA: return "RECHAZADA";
            case RECIBIDA: return "RECIBIDA";
            default: return estado;
        }
    }

    public static boolean pendiente(String estado) {
        return ENVIADA.equals(estado) || EN_REVISION.equals(estado);
    }

    public static boolean finalizada(String estado) {
        return RECHAZADA.equals(estado) || RECIBIDA.equals(estado);
    }

    private EstadoDonacion() {}
}
