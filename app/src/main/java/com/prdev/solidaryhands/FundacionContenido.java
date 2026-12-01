package com.prdev.solidaryhands;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ============================================================================
 *  CONTENIDO DINÁMICO DE CADA FUNDACIÓN (Novedades / Trabajos / Personas)
 * ============================================================================
 */
public final class FundacionContenido {

    public static class Entrada implements Serializable {
        public final String titulo;
        public final String categoria;
        public final String fecha;
        public final String descripcion;
        public final String videoUrl;
        public final String extraInfo; // Métrica, rol o estado

        public Entrada(String titulo, String categoria, String fecha, String descripcion, String videoUrl) {
            this(titulo, categoria, fecha, descripcion, videoUrl, "");
        }

        public Entrada(String titulo, String categoria, String fecha, String descripcion, String videoUrl, String extraInfo) {
            this.titulo = titulo;
            this.categoria = categoria;
            this.fecha = fecha;
            this.descripcion = descripcion;
            this.videoUrl = videoUrl == null ? "" : videoUrl.trim();
            this.extraInfo = extraInfo == null ? "" : extraInfo.trim();
        }

        public boolean tieneVideo() {
            return extraerIdYoutube(videoUrl) != null;
        }
    }

    public static class Contenido implements Serializable {
        public final List<Entrada> novedades = new ArrayList<>();
        public final List<Entrada> trabajos = new ArrayList<>();
        public final List<Entrada> personas = new ArrayList<>();

        public Contenido copiar() {
            Contenido copia = new Contenido();
            copia.novedades.addAll(novedades);
            copia.trabajos.addAll(trabajos);
            copia.personas.addAll(personas);
            return copia;
        }
    }

    private FundacionContenido() {}

    /** Devuelve el contenido según el nombre de la fundación. */
    public static Contenido obtener(String nombreFundacion, String programas, boolean demo) {
        String n = nombreFundacion == null ? "" : nombreFundacion.toLowerCase();
        if (n.contains("alalay")) {
            return alalay();
        } else if (n.contains("pallini") || n.contains("palliri")) {
            return pallini();
        } else if (n.contains("world vision")) {
            return worldVision();
        }
        return demo ? generico(nombreFundacion, programas) : new Contenido();
    }

    // =========================================================================
    //  FUNDACIÓN ALALAY
    // =========================================================================
    private static Contenido alalay() {
        Contenido c = new Contenido();

        // ---- NOVEDADES ----
        c.novedades.add(new Entrada(
                "Campaña Abrigo y Esperanza 2026",
                "VOLUNTARIADO",
                "28 de Noviembre 2026",
                "Iniciamos la recolección de frazadas y ropa abrigada para niños y adolescentes en situación de calle en La Paz y El Alto.",
                "<iframe width=\"1182\" height=\"665\" src=\"https://www.youtube.com/embed/2jyniTLXNrk\" title=\"De las Calles a un Futuro con Esperanza | 35 años de ALALAY Transformando Vidas en Bolivia\" frameborder=\"0\" allow=\"accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share\" referrerpolicy=\"strict-origin-when-cross-origin\" allowfullscreen></iframe>",
                "Campaña Activa"
        ));
        c.novedades.add(new Entrada(
                "Jornada de Arte y Expresión Infantil",
                "ACTIVIDAD",
                "15 de Noviembre 2026",
                "Más de 80 niños compartieron una tarde de pintura y recreación fortaleciendo sus habilidades socioemocionales.",
                "",
                "Completada"
        ));
        c.novedades.add(new Entrada(
                "Entrega de Alimentos y Kits Nutricionales",
                "NOTICIA",
                "02 de Noviembre 2026",
                "Gracias al apoyo de donantes solidarios entregamos canastas de alimentos a 45 familias en extrema vulnerabilidad.",
                "",
                "Impacto Local"
        ));

        // ---- TRABAJOS (PROYECTOS Y LOGROS) ----
        c.trabajos.add(new Entrada(
                "Comedores y Nutrición Infantil",
                "NUTRICIÓN",
                "En Ejecución",
                "Distribución diaria de almuerzos balanceados y seguimiento nutricional para prevenir la desnutrición infantil.",
                "",
                "350 niños beneficiados"
        ));
        c.trabajos.add(new Entrada(
                "Casas de Acogida y Protección",
                "PROTECCIÓN SOCIAL",
                "Activo",
                "Albergue temporal seguro con acompañamiento psicológico, legal y pedagógico para niños en situación de riesgo.",
                "",
                "120 albergados"
        ));
        c.trabajos.add(new Entrada(
                "Reinserción y Tutoría Escolar",
                "EDUCACIÓN",
                "En Marcha",
                "Acompañamiento escolar personalizado para nivelación académica y permanencia en el sistema educativo.",
                "",
                "95% aprobación"
        ));

        // ---- PERSONAS (EQUIPO Y VOLUNTARIOS) ----
        c.personas.add(new Entrada(
                "Lic. Claudia Morales",
                "Directora de Operaciones",
                "Miembro desde 2018",
                "Coordina los programas de acogida y bienestar integral de los niños.",
                "",
                "Equipo"
        ));
        c.personas.add(new Entrada(
                "Dr. Fernando Gutiérrez",
                "Médico Pediatra Voluntario",
                "Voluntario desde 2021",
                "Realiza controles de salud periódicos a los beneficiarios.",
                "",
                "Voluntario"
        ));
        c.personas.add(new Entrada(
                "Lucía Fernández",
                "Coordinadora de Voluntariado",
                "Miembro desde 2023",
                "Organiza a los jóvenes y equipos que apoyan en las campañas solidarias.",
                "",
                "Equipo"
        ));
        c.personas.add(new Entrada(
                "Mateo Quispe",
                "Joven Becario de Alalay",
                "Testimonio 2025",
                "Graduado del programa de secundaria y actualmente estudiante universitario.",
                "",
                "Beneficiario"
        ));
        return c;
    }

    // =========================================================================
    //  FUNDACIÓN PALLINI
    // =========================================================================
    private static Contenido pallini() {
        Contenido c = new Contenido();

        // ---- NOVEDADES ----
        c.novedades.add(new Entrada(
                "Torneo Deportivo por la Paz y Convivencia",
                "DEPORTE Y VALORES",
                "20 de Noviembre 2026",
                "Campeonato relámpago interbarrial promoviendo el compañerismo y la prevención de la violencia juvenil.",
                "https://youtu.be/Tmfk5NbgRi0",
                "Campaña Activa"
        ));
        c.novedades.add(new Entrada(
                "Inauguración de la Nueva Ludoteca Comunitaria",
                "EDUCACIÓN",
                "08 de Noviembre 2026",
                "Espacio equipado con juegos didácticos y biblioteca para apoyo a escolares del barrio.",
                "",
                "Nueva Apertura"
        ));

        // ---- TRABAJOS ----
        c.trabajos.add(new Entrada(
                "Escuela de Fútbol y Valores",
                "DEPORTE Y DESARROLLO",
                "Activo",
                "Entrenamientos deportivos semanales acompañados de talleres de valores humanos y liderazgo.",
                "",
                "240 jóvenes"
        ));
        c.trabajos.add(new Entrada(
                "Aulas Digitales de Alfabetización",
                "TECNOLOGÍA",
                "En Ejecución",
                "Capacitación básica en computación e internet para escolares y adultos mayores.",
                "",
                "180 alumnos"
        ));
        c.trabajos.add(new Entrada(
                "Talleres Productivos para Madres",
                "EMPRENDIMIENTO",
                "En Marcha",
                "Cursos cortos de repostería y corte y confección para el sustento de familias de la zona.",
                "",
                "60 familias"
        ));

        // ---- PERSONAS ----
        c.personas.add(new Entrada(
                "Marco Pallini",
                "Fundador y Presidente",
                "Desde 2015",
                "Impulsor del desarrollo deportivo y social de la comunidad.",
                "",
                "Equipo"
        ));
        c.personas.add(new Entrada(
                "Prof. Gabriel Mendoza",
                "Entrenador Deportivo",
                "Voluntario Líder",
                "Coordina los torneos y entrenamientos formativos con jóvenes.",
                "",
                "Voluntario"
        ));
        c.personas.add(new Entrada(
                "Valeria Zambrana",
                "Psicóloga Social",
                "Equipo Técnico",
                "Acompañamiento familiar y fortalecimiento de vínculos comunitarios.",
                "",
                "Equipo"
        ));
        return c;
    }

    // =========================================================================
    //  WORLD VISION BOLIVIA
    // =========================================================================
    private static Contenido worldVision() {
        Contenido c = new Contenido();

        // ---- NOVEDADES ----
        c.novedades.add(new Entrada(
                "Agua Segura y Saneamiento en Comunidades Rurales",
                "AGUA POTABLE",
                "18 de Noviembre 2026",
                "Inauguración de 3 sistemas de cosecha de agua de lluvia beneficiando a más de 500 familias.",
                "https://www.youtube.com/watch?v=Io0fBr1XBUA",
                "Impacto Regional"
        ));
        c.novedades.add(new Entrada(
                "Campaña Nacional: Niñez Protegida",
                "PROTECCIÓN",
                "05 de Noviembre 2026",
                "Talleres escolares y comunitarios sobre derechos de la niñez y prevención de la violencia intrafamiliar.",
                "",
                "Campaña Activa"
        ));

        // ---- TRABAJOS ----
        c.trabajos.add(new Entrada(
                "Sistemas de Cosecha de Agua Limpia",
                "SANEAMIENTO",
                "En Marcha",
                "Construcción de tanques comunitarios y capacitación en manejo de agua potable.",
                "",
                "1,500 beneficiados"
        ));
        c.trabajos.add(new Entrada(
                "Seguimiento y Nutrición Infantil",
                "SALUD INTEGRAL",
                "Activo",
                "Controles de peso y talla, distribución de micronutrientes y educación alimentaria.",
                "",
                "2,800 niños"
        ));
        c.trabajos.add(new Entrada(
                "Habilidades Técnicas para Jóvenes",
                "EDUCACIÓN",
                "En Ejecución",
                "Formación en liderazgo, robótica y competencias laborales para adolescentes.",
                "",
                "850 estudiantes"
        ));

        // ---- PERSONAS ----
        c.personas.add(new Entrada(
                "Ing. Roberto Calvo",
                "Coordinador de Proyectos Rurales",
                "Desde 2019",
                "Especialista en desarrollo comunitario y gestión de agua segura.",
                "",
                "Equipo"
        ));
        c.personas.add(new Entrada(
                "Lic. Andrea Vargas",
                "Especialista en Protección Infantil",
                "Desde 2022",
                "Facilita talleres con padres de familia y autoridades educativas.",
                "",
                "Equipo"
        ));
        c.personas.add(new Entrada(
                "Carlos Choque",
                "Líder Comunitario Voluntario",
                "Voluntario Local",
                "Enlace de comunicación y trabajo conjunto con las familias beneficiarias.",
                "",
                "Voluntario"
        ));
        return c;
    }

    // =========================================================================
    //  CUALQUIER OTRA FUNDACIÓN (GENERADA O CARGADA DESDE SUPABASE)
    // =========================================================================
    private static Contenido generico(String nombre, String programas) {
        Contenido c = new Contenido();
        String n = (nombre == null || nombre.isEmpty()) ? "esta fundación" : nombre;

        c.novedades.add(new Entrada(
                "Campaña de Apoyo Social 2026",
                "NOVEDADES",
                "Noviembre 2026",
                "Estamos canalizando donaciones y ayuda directa a través de " + n + ". Súmate con tu donación.",
                "",
                "Activa"
        ));
        c.trabajos.add(new Entrada(
                "Programas de Asistencia Comunitaria",
                "PROGRAMA",
                "Activo",
                (programas == null || programas.isEmpty())
                        ? "Programas integrales de apoyo y donaciones directas a familias vulnerables."
                        : programas,
                "",
                "En desarrollo"
        ));
        c.personas.add(new Entrada(
                "Equipo de " + n,
                "PERSONAS",
                "Equipo Principal",
                "Personas comprometidas trabajando día a día por la comunidad y el bienestar social.",
                "",
                "Equipo"
        ));
        return c;
    }

    // =========================================================================
    //  UTILIDADES DE YOUTUBE
    // =========================================================================
    private static final Pattern PATRON_YOUTUBE = Pattern.compile(
            "(?:youtu\\.be/|youtube\\.com/(?:watch\\?(?:.*&)?v=|embed/|shorts/|live/|v/))([A-Za-z0-9_-]{11})");

    public static String extraerIdYoutube(String url) {
        if (url == null || url.trim().isEmpty()) return null;
        Matcher m = PATRON_YOUTUBE.matcher(url.trim());
        return m.find() ? m.group(1) : null;
    }

    public static String miniaturaYoutube(String url) {
        String id = extraerIdYoutube(url);
        return id == null ? null : "https://img.youtube.com/vi/" + id + "/hqdefault.jpg";
    }
}
