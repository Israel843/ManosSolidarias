package com.prdev.solidaryhands.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class DonacionSupabase {
    public static final String CAMPOS_CON_PORTADA =
            "*,fundacion:fundaciones(nombre),fotos:fotos_donacion(url_foto,tipo_foto)";
    @SerializedName("id")
    private Long id;
    @SerializedName("donante_id")
    private String donanteId;
    @SerializedName("fundacion_id")
    private Long fundacionId;
    @SerializedName("necesidad_id")
    private Long necesidadId;
    @SerializedName("tipo_objeto")
    private String tipoObjeto;
    @SerializedName("categoria")
    private String categoria;
    @SerializedName("descripcion")
    private String descripcion;
    @SerializedName("cantidad")
    private Double cantidad;
    @SerializedName("unidad")
    private String unidad;
    @SerializedName("condicion")
    private String condicion;
    @SerializedName("tipo_entrega")
    private String tipoEntrega;
    @SerializedName("puntaje_ia")
    private Double puntajeIa;
    @SerializedName("estado")
    private String estado;
    @SerializedName("fecha_registro")
    private String fechaRegistro;
    @SerializedName("direccion_retiro")
    private String direccionRetiro;
    @SerializedName("fecha_entrega")
    private String fechaEntrega;
    @SerializedName("lugar_entrega")
    private String lugarEntrega;
    @SerializedName("instrucciones_entrega")
    private String instruccionesEntrega;
    @SerializedName("motivo_rechazo")
    private String motivoRechazo;
    @SerializedName("fecha_recepcion")
    private String fechaRecepcion;
    @SerializedName("revision_gestion")
    private Long revisionGestion;
    @SerializedName("fundacion")
    private FundacionResumen fundacion;
    @SerializedName("fotos")
    private List<FotoDonacionRemota> fotos;

    public DonacionSupabase() {}

    public DonacionSupabase(String donanteId, Long fundacionId, Long necesidadId,
                            String tipoObjeto, String categoria, String descripcion,
                            double cantidad, String unidad, String condicion,
                            String tipoEntrega, Double puntajeIa, String estado) {
        this.donanteId = donanteId;
        this.fundacionId = fundacionId;
        this.necesidadId = necesidadId;
        this.tipoObjeto = tipoObjeto;
        this.categoria = categoria;
        this.descripcion = descripcion;
        this.cantidad = cantidad;
        this.unidad = unidad;
        this.condicion = condicion;
        this.tipoEntrega = tipoEntrega;
        this.puntajeIa = puntajeIa;
        this.estado = EstadoDonacion.codigo(estado);
    }

    public Long getId() { return id; }
    public Long getFundacionId() { return fundacionId; }
    public String getTipoEntrega() { return texto(tipoEntrega); }
    public String getEstado() { return EstadoDonacion.desdeCodigo(estado); }
    public String getDireccionRetiro() { return texto(direccionRetiro); }
    public void setDireccionRetiro(String direccionRetiro) { this.direccionRetiro = direccionRetiro; }
    public String getFechaEntrega() { return texto(fechaEntrega); }
    public String getLugarEntrega() { return texto(lugarEntrega); }
    public String getInstruccionesEntrega() { return texto(instruccionesEntrega); }
    public String getMotivoRechazo() { return texto(motivoRechazo); }
    public String getFechaRecepcion() { return texto(fechaRecepcion); }
    public Long getRevisionGestion() { return revisionGestion; }

    public boolean tieneFotoFrontal() {
        if (fotos == null) return false;
        for (FotoDonacionRemota foto : fotos) {
            if (foto != null && foto.tieneUrlSegura() && "FRONTAL".equalsIgnoreCase(foto.getTipo())) return true;
        }
        return false;
    }

    private String texto(String valor) { return valor == null ? "" : valor; }

    public Donacion toDonacion() {
        String nombreFundacion = fundacion != null ? fundacion.nombre : "Fundación";
        String cantidadTexto = cantidad != null && cantidad == Math.rint(cantidad)
                ? String.valueOf(cantidad.longValue()) : String.valueOf(cantidad != null ? cantidad : 0);
        Donacion donacion = new Donacion(donanteId, tipoObjeto, categoria, descripcion,
                cantidadTexto, unidad, condicion, tipoEntrega, nombreFundacion,
                fechaRegistro != null ? fechaRegistro : "", getEstado());
        donacion.setId(id);
        donacion.setUrlPortada(urlPortada());
        return donacion;
    }

    private String urlPortada() {
        if (fotos == null) return null;
        String alternativa = null;
        for (FotoDonacionRemota foto : fotos) {
            if (foto == null || !foto.tieneUrlSegura()) continue;
            if ("FRONTAL".equalsIgnoreCase(foto.getTipo())) return foto.getUrl();
            if (alternativa == null) alternativa = foto.getUrl();
        }
        return alternativa;
    }

    public static class FundacionResumen {
        @SerializedName("nombre")
        private String nombre;
    }
}
