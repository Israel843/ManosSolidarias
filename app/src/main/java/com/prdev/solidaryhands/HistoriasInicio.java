package com.prdev.solidaryhands;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class HistoriasInicio {
    // Añade aquí el título y el enlace público de cada video, en el orden de publicación.
    static final List<Historia> VIDEOS = Collections.unmodifiableList(Arrays.asList(
            new Historia("Historia solidaria 1", "https://www.youtube.com/shorts/QiEiVBLI6m8"),
            new Historia("Historia solidaria 2", "https://www.youtube.com/shorts/jv1o9l_o4PI")
    ));

    private HistoriasInicio() {}

    static final class Historia {
        final String titulo;
        final String enlace;

        Historia(String titulo, String enlace) {
            this.titulo = titulo;
            this.enlace = enlace;
        }
    }
}
