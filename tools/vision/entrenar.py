"""Entrena y evalúa un candidato TFLite con fotos agrupadas por objeto físico."""

import argparse
import hashlib
import json
from pathlib import Path
from statistics import mean
from tempfile import TemporaryDirectory


def cargar_conjunto(raiz):
    raiz = raiz.resolve()
    casos = json.loads((raiz / "benchmark.json").read_text(encoding="utf-8-sig"))
    if not isinstance(casos, list):
        raise ValueError("El manifiesto debe ser una lista de objetos.")

    ids, firmas, categorias = set(), {}, {}
    partes = {nombre: [] for nombre in ("train", "validation", "test")}
    for caso in casos:
        if not isinstance(caso, dict):
            raise ValueError("Cada caso debe ser un objeto JSON.")
        for campo in ("id", "label", "category", "split"):
            if not isinstance(caso.get(campo), str) or not caso[campo].strip():
                raise ValueError(f"Falta el campo {campo} en un caso.")
        identificador = caso["id"]
        if identificador in ids or caso["split"] not in partes:
            raise ValueError(f"ID repetido o partición inválida: {identificador}.")
        ids.add(identificador)
        etiqueta = caso["label"]
        if categorias.setdefault(etiqueta, caso["category"]) != caso["category"]:
            raise ValueError(f"La etiqueta {etiqueta} tiene más de una categoría.")

        rutas = caso.get("photos")
        if not isinstance(rutas, list) or not 3 <= len(rutas) <= 4:
            raise ValueError(f"{identificador}: incluye tres o cuatro fotos, en orden de captura.")
        fotos = []
        for ruta in rutas:
            if not isinstance(ruta, str) or Path(ruta).is_absolute() or "\\" in ruta:
                raise ValueError(f"{identificador}: usa rutas relativas con '/'.")
            archivo = (raiz / ruta).resolve()
            if not archivo.is_relative_to(raiz) or not archivo.is_file():
                raise ValueError(f"{identificador}: foto ausente o fuera del conjunto: {ruta!r}.")
            with archivo.open("rb") as contenido:
                firma = hashlib.file_digest(contenido, "sha256").digest()
            if firma in firmas:
                raise ValueError(f"Foto repetida en {firmas[firma]} y {identificador}.")
            firmas[firma] = identificador
            fotos.append(archivo)
        partes[caso["split"]].append((identificador, etiqueta, fotos))

    if len(categorias) < 2:
        raise ValueError("Se necesitan al menos dos clases.")
    for nombre, casos_parte in partes.items():
        faltantes = categorias.keys() - {caso[1] for caso in casos_parte}
        if faltantes:
            raise ValueError(f"{nombre} no tiene casos para: {', '.join(sorted(faltantes))}.")
    return partes, categorias


def metricas(resultados, umbral):
    sugerencias = [fila for fila in resultados if fila["confianza"] >= umbral]
    aciertos = [fila for fila in sugerencias if fila["esperado"] == fila["prediccion"]]
    return {
        "casos": len(resultados),
        "sugerencias": len(sugerencias),
        "abstenciones": len(resultados) - len(sugerencias),
        "cobertura": len(sugerencias) / len(resultados),
        "precision_objeto_y_categoria": len(aciertos) / len(sugerencias) if sugerencias else None,
    }


def entrenar(partes, categorias, salida, epocas, precision_objetivo):
    import numpy as np
    import tensorflow as tf
    from PIL import Image, ImageOps

    lado = 224
    etiquetas = sorted(categorias)
    indice = {nombre: i for i, nombre in enumerate(etiquetas)}
    tf.keras.utils.set_random_seed(42)

    def leer(ruta):
        with Image.open(ruta) as original:
            imagen = ImageOps.exif_transpose(original).convert("RGB")
            imagen = ImageOps.pad(imagen, (lado, lado), Image.Resampling.BILINEAR, color=(127, 127, 127))
            return np.asarray(imagen, dtype=np.float32)

    def datos(casos, mezclar):
        def mostrar_fotos():
            for _, etiqueta, fotos in casos:
                for ruta in fotos:
                    yield leer(ruta), np.int32(indice[etiqueta])

        conjunto = tf.data.Dataset.from_generator(
            mostrar_fotos,
            output_signature=(
                tf.TensorSpec((lado, lado, 3), tf.float32), tf.TensorSpec((), tf.int32)
            ),
        )
        cantidad_fotos = sum(len(fotos) for _, _, fotos in casos)
        conjunto = conjunto.apply(tf.data.experimental.assert_cardinality(cantidad_fotos))
        if mezclar:
            conjunto = conjunto.shuffle(64, seed=42)
        return conjunto.batch(16).prefetch(1)

    base = tf.keras.applications.MobileNetV2(
        input_shape=(lado, lado, 3), include_top=False, weights="imagenet"
    )
    base.trainable = False
    entrada = tf.keras.Input((lado, lado, 3), dtype=tf.float32)
    normalizada = tf.keras.layers.Rescaling(1.0 / 127.5, offset=-1)(entrada)
    rasgos = base(normalizada, training=False)
    rasgos = tf.keras.layers.GlobalAveragePooling2D()(rasgos)
    resultados = tf.keras.layers.Dense(len(etiquetas), activation="softmax")(rasgos)
    modelo = tf.keras.Model(entrada, resultados)
    modelo.compile(optimizer="adam", loss="sparse_categorical_crossentropy", metrics=["accuracy"])
    modelo.fit(
        datos(partes["train"], True),
        validation_data=datos(partes["validation"], False),
        epochs=epocas,
        callbacks=[tf.keras.callbacks.EarlyStopping(patience=3, restore_best_weights=True)],
    )

    with TemporaryDirectory() as exportacion:
        modelo.export(exportacion)
        candidato = tf.lite.TFLiteConverter.from_saved_model(exportacion).convert()
    interprete = tf.lite.Interpreter(model_content=candidato)
    interprete.allocate_tensors()
    entrada_tflite = interprete.get_input_details()[0]["index"]
    salida_tflite = interprete.get_output_details()[0]["index"]

    def evaluar(casos):
        filas = []
        for identificador, etiqueta, fotos in casos:
            puntajes = []
            for foto in fotos:
                interprete.set_tensor(entrada_tflite, leer(foto)[None, ...])
                interprete.invoke()
                puntajes.append(interprete.get_tensor(salida_tflite)[0])
            promedio = [mean(columna) for columna in zip(*puntajes)]
            mejor = int(np.argmax(promedio))
            filas.append({
                "id": identificador, "esperado": etiqueta,
                "prediccion": etiquetas[mejor], "confianza": float(promedio[mejor]),
            })
        return filas

    validacion = evaluar(partes["validation"])
    umbral = 1.01
    for opcion in (0.50, 0.60, 0.70, 0.80, 0.90, 0.95):
        precision = metricas(validacion, opcion)["precision_objeto_y_categoria"]
        if precision is not None and precision >= precision_objetivo:
            umbral = opcion
            break

    prueba = evaluar(partes["test"])
    informe = {
        "umbral_elegido_en_validacion": umbral,
        "precision_objetivo_en_validacion": precision_objetivo,
        "validation": metricas(validacion, umbral),
        "test": metricas(prueba, umbral),
        "resultados_test": prueba,
        "labels": [{"label": nombre, "category": categorias[nombre]} for nombre in etiquetas],
    }
    salida.mkdir(parents=True, exist_ok=False)
    (salida / "candidato.tflite").write_bytes(candidato)
    (salida / "informe.json").write_text(
        json.dumps(informe, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    print(json.dumps(informe["test"], indent=2))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("conjunto", type=Path)
    parser.add_argument("--validar", action="store_true", help="Revisa las fotos y particiones sin entrenar.")
    parser.add_argument("--salida", type=Path)
    parser.add_argument("--epocas", type=int, default=15)
    parser.add_argument("--precision-validacion", type=float, default=0.90)
    args = parser.parse_args()
    if args.epocas < 1 or not 0 < args.precision_validacion <= 1:
        parser.error("Usa al menos una época y una precisión objetivo entre 0 y 1.")
    if not args.validar and (not args.salida or args.salida.exists()):
        parser.error("Indica --salida con una carpeta nueva para entrenar.")
    try:
        partes, categorias = cargar_conjunto(args.conjunto)
        print("Objetos por partición:", {nombre: len(casos) for nombre, casos in partes.items()})
        if not args.validar:
            entrenar(partes, categorias, args.salida, args.epocas, args.precision_validacion)
    except (OSError, ValueError, ImportError) as error:
        parser.exit(1, f"Error: {error}\n")


if __name__ == "__main__":
    main()
