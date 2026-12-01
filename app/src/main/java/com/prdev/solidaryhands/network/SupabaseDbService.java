package com.prdev.solidaryhands.network;

import com.prdev.solidaryhands.models.DonacionSupabase;
import com.prdev.solidaryhands.models.Fundacion;
import com.prdev.solidaryhands.models.FotoDonacionRemota;
import com.prdev.solidaryhands.models.Necesidad;
import com.prdev.solidaryhands.models.NotificacionDonacion;
import com.prdev.solidaryhands.models.Perfil;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.PATCH;
import retrofit2.http.Query;

public interface SupabaseDbService {

    // Consultar perfil de usuario por ID (eq.{user_id})
    @GET("rest/v1/profiles?select=*")
    Call<List<Perfil>> getProfile(@Query("id") String idFilter);

    // Crear o actualizar perfil en la tabla profiles
    @POST("rest/v1/profiles")
    Call<Void> upsertProfile(
            @Header("Prefer") String prefer,
            @Body Perfil perfil
    );

    @GET("rest/v1/fundaciones?select=id,usuario_id,nombre,descripcion,direccion,ciudad,telefono,correo&usuario_id=not.is.null&order=nombre.asc")
    Call<List<Fundacion>> getFundaciones();

    @GET("rest/v1/fundaciones?limit=2")
    Call<List<Fundacion>> getFundacionPorUsuario(@Query("usuario_id") String usuarioIdFilter,
                                                @Query("select") String campos);

    @GET("rest/v1/fundaciones?select=*&limit=1")
    Call<List<Fundacion>> getFichaFundacion(@Query("id") String idFilter);

    @PATCH("rest/v1/fundaciones")
    Call<List<Fundacion>> updateFichaFundacion(
            @Header("Prefer") String prefer,
            @Query("id") String idFilter,
            @Query("usuario_id") String usuarioIdFilter,
            @Query("revision_ficha") String revisionFilter,
            @Body Map<String, Object> cambios
    );

    @GET("rest/v1/necesidades")
    Call<List<Necesidad>> getNecesidadesActivas(
            @Query(value = "select", encoded = true) String select,
            @Query("estado") String estadoFilter
    );

    @GET("rest/v1/necesidades")
    Call<List<Necesidad>> getNecesidadesDeFundacion(
            @Query(value = "select", encoded = true) String select,
            @Query("fundacion_id") String fundacionIdFilter,
            @Query("order") String orden
    );

    @POST("rest/v1/necesidades")
    Call<List<Necesidad>> insertNecesidad(
            @Header("Prefer") String prefer,
            @Body Necesidad necesidad
    );

    @PATCH("rest/v1/necesidades")
    Call<Void> updateEstadoNecesidad(
            @Query("id") String idFilter,
            @Body Map<String, String> cambios
    );

    @GET("rest/v1/donaciones")
    Call<List<DonacionSupabase>> getDonacionesDonante(
            @Query(value = "select", encoded = true) String select,
            @Query("donante_id") String donanteIdFilter,
            @Query("order") String orden
    );

    @GET("rest/v1/donaciones")
    Call<List<DonacionSupabase>> getDonacionesFundacion(
            @Query(value = "select", encoded = true) String select,
            @Query("fundacion_id") String fundacionIdFilter,
            @Query("order") String orden
    );

    @POST("rest/v1/donaciones")
    Call<List<DonacionSupabase>> insertDonacion(
            @Header("Prefer") String prefer,
            @Body DonacionSupabase donacion
    );

    @GET("rest/v1/donaciones?select=" + DonacionSupabase.CAMPOS_CON_PORTADA + "&limit=1")
    Call<List<DonacionSupabase>> getSolicitudDonacion(@Query("id") String idFilter);

    @GET("rest/v1/fotos_donacion?select=url_foto,tipo_foto&order=id.asc&limit=12")
    Call<List<FotoDonacionRemota>> getFotosDonacion(@Query("donacion_id") String donacionIdFilter);

    @POST("rest/v1/rpc/gestionar_solicitud_donacion")
    Call<Long> gestionarSolicitudDonacion(@Body Map<String, Object> gestion);

    @GET("rest/v1/notificaciones_donacion?select=id,donacion_id,evento,fecha,leida,donacion:donaciones(tipo_objeto)&order=id.desc")
    Call<List<NotificacionDonacion>> getNotificacionesDonacion(@Query("limit") int limite,
                                                                @Query("id") String antesDe);

    @PATCH("rest/v1/notificaciones_donacion")
    Call<Void> marcarNotificacionDonacion(
            @Query("id") String idFilter,
            @Body Map<String, Boolean> cambios
    );
}
