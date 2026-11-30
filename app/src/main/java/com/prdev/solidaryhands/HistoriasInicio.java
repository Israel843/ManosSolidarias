package com.prdev.solidaryhands;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Videos reales usados únicamente como contenido de demostración. */
final class HistoriasInicio {
    static final List<Historia> VIDEOS = Collections.unmodifiableList(Arrays.asList(
            new Historia(
                    "Japón · Donación de insumos terapéuticos",
                    SupabaseConfigDemo.url("red_cross_donation_demo.mp4"),
                    "https://d34w7g4gy10iej.cloudfront.net/video/2503/DOD_110873911/DOD_110873911.mp4",
                    "https://thumb.wikimedia.org/wikipedia/commons/thumb/9/9b/American_Red_Cross_Donation_%28955904%29.webm/960px--American_Red_Cross_Donation_%28955904%29.webm.jpg",
                    "JAPÓN · 2025 · 30 s",
                    "Registro de una donación de suministros terapéuticos de la Cruz Roja a una clínica naval en Sasebo, Japón, en marzo de 2025.",
                    "Video: U.S. Navy, Colin Lightner / DVIDS. Dominio público (EE. UU.)."
            ),
            new Historia(
                    "Panamá · Mochilas para volver a clases",
                    SupabaseConfigDemo.url("school_backpack_donation_demo.mp4"),
                    "https://d34w7g4gy10iej.cloudfront.net/video/2504/DOD_110930521/DOD_110930521.mp4",
                    "https://thumb.wikimedia.org/wikipedia/commons/thumb/4/47/Back-to-school_Donation_event_%28959088%29.webm/960px--Back-to-school_Donation_event_%28959088%29.webm.jpg",
                    "PANAMÁ · 2025 · 30 s",
                    "Registro de una actividad de entrega de mochilas escolares en Tocumen, Panamá, en abril de 2025.",
                    "Video: U.S. Army, Sgt. Macaydan Hawkins / DVIDS. Dominio público (EE. UU.)."
            ),
            new Historia(
                    "Colombia · Llegan suministros de ayuda a Medellín",
                    SupabaseConfigDemo.url("colombia_earthquake_relief_demo.mp4"),
                    "https://d34w7g4gy10iej.cloudfront.net/video/2608/DOD_111911792/DOD_111911792.mp4",
                    "https://commons.wikimedia.org/wiki/Special:FilePath/Colombia_Earthquake_relief_supplies_offload_from_a_C-17_(9877481).jpg?width=960",
                    "MEDELLÍN, COLOMBIA · 2026 · 36 s",
                    "Personal de la Fuerza Aérea de EE. UU. descarga suministros de ayuda en Medellín tras el sismo de agosto de 2026.",
                    "Video: U.S. Southern Command, SSgt Christopher Bermudez / DVIDS. Dominio público (EE. UU.)."
            ),
            new Historia(
                    "Venezuela · Una cadena de ayuda entre países",
                    "https://d34w7g4gy10iej.cloudfront.net/video/2606/DOD_111804714/DOD_111804714.mp4",
                    "",
                    null,
                    "PANAMÁ → VENEZUELA · 2026 · 1:25",
                    "Comunidades de Panamá organizan alimentos, productos de higiene y otros suministros para apoyar a personas afectadas por sismos en Venezuela.",
                    "Video: U.S. Army, Pfc. Oshon Trowbridge / DVIDS. Dominio público (EE. UU.); no implica respaldo institucional."
            )
    ));

    private HistoriasInicio() {}

    static final class Historia {
        final String titulo;
        final String videoUrl;
        final String fallbackUrl;
        final String thumbnailUrl;
        final String meta;
        final String descripcion;
        final String credito;

        Historia(String titulo, String videoUrl, String fallbackUrl, String thumbnailUrl,
                 String meta, String descripcion, String credito) {
            this.titulo = titulo;
            this.videoUrl = videoUrl;
            this.fallbackUrl = fallbackUrl;
            this.thumbnailUrl = thumbnailUrl;
            this.meta = meta;
            this.descripcion = descripcion;
            this.credito = credito;
        }
    }

    /** URL pública del bucket que se crea con supabase/demo_videos_storage.sql. */
    private static final class SupabaseConfigDemo {
        static String url(String fileName) {
            return com.prdev.solidaryhands.network.SupabaseConfig.SUPABASE_URL
                    + "storage/v1/object/public/demo-videos/" + fileName;
        }
    }
}
