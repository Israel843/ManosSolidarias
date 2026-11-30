package com.prdev.solidaryhands.models;

import com.google.gson.annotations.SerializedName;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Donación tal como la ve el panel de la fundación (incluye las fotos del donante). */
public class SolicitudDonacion {
    public static final String BORRADOR = "BORRADOR";
    public static final String ENVIADA = "ENVIADA";
    public static final String EN_REVISION = "EN_REVISION";
    public static final String ACEPTADA = "ACEPTADA";
    public static final String RECHAZADA = "RECHAZADA";

    @SerializedName("id") private Long id;
    @SerializedName("donante_id") private String donanteId;
    @SerializedName("necesidad_id") private Long necesidadId;
    @SerializedName("tipo_objeto") private String tipoObjeto;
    @SerializedName("categoria") private String categoria;
    @SerializedName("descripcion") private String descripcion;
    @SerializedName("cantidad") private Double cantidad;
    @SerializedName("unidad") private String unidad;
    @SerializedName("condicion") private String condicion;
    @SerializedName("tipo_entrega") private String tipoEntrega;
    @SerializedName("puntaje_ia") private Double puntajeIa;
    @SerializedName("estado") private String estado;
    @SerializedName("fecha_registro") private String fechaRegistro;
    @SerializedName("fotos") private List<FotoDonacion> fotos;

    public Long getId() { return id; }
    public String getDonanteId() { return donanteId; }
    public Long getNecesidadId() { return necesidadId; }
    public String getTipoObjeto() { return tipoObjeto != null ? tipoObjeto : ""; }
    public String getCategoria() { return categoria != null ? categoria : ""; }
    public String getCondicion() { return condicion != null ? condicion : ""; }
    public String getTipoEntrega() { return tipoEntrega != null ? tipoEntrega : ""; }
    public Double getPuntajeIa() { return puntajeIa; }
    public String getFechaRegistro() { return fechaRegistro != null ? fechaRegistro : ""; }

    /** Acepta "ENVIADA", "Enviada", "En revisión", "EN_REVISION"... y devuelve el código. */
    public static String normalizar(String valor) {
        String e = valor == null ? "" : valor.trim().toUpperCase(Locale.ROOT);
        if (e.startsWith("BORRAD")) return BORRADOR;
        if (e.startsWith("EN_REV") || e.startsWith("EN REV")) return EN_REVISION;
        if (e.startsWith("ACEPT")) return ACEPTADA;
        if (e.startsWith("RECHAZ")) return RECHAZADA;
        return ENVIADA;
    }

    public String getEstadoCodigo() { return normalizar(estado); }

    public void setEstadoLocal(String codigo) { this.estado = normalizar(codigo); }

    /** Descripción sin la línea técnica "[Puntuación IA: ...]". */
    public String getDescripcionLimpia() {
        if (descripcion == null) return "";
        int marca = descripcion.indexOf("[Puntuación IA");
        return (marca >= 0 ? descripcion.substring(0, marca) : descripcion).trim();
    }

    public String getCantidadTexto() {
        double valor = cantidad != null ? cantidad : 0d;
        String numero = valor == Math.rint(valor)
                ? String.valueOf((long) valor) : new DecimalFormat("0.##").format(valor);
        return unidad != null && !unidad.isEmpty() ? numero + " " + unidad : numero;
    }

    /** Frente, atrás, etiqueta y extra. Nunca devuelve null. */
    public List<FotoDonacion> getFotosOrdenadas() {
        List<FotoDonacion> lista = new ArrayList<>();
        if (fotos != null) lista.addAll(fotos);
        Collections.sort(lista, (a, b) -> Integer.compare(a.getOrden(), b.getOrden()));
        return lista;
    }
}
