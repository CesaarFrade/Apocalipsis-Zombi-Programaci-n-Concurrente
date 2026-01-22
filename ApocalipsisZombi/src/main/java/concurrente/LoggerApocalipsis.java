/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package concurrente;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Singleton encargado de gestionar el log global de eventos en "apocalipsis.txt".
 * Asegura la creación única de la instancia y el acceso sincronizado al writer.
 *
 * @author César
 */
public class LoggerApocalipsis {
    // Instancia única (singleton)
    private static LoggerApocalipsis instancia;
    // Writer para escribir en el fichero de log, con auto-flush activado
    private final PrintWriter writer;
    // Fomrato de la fechha
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Constructor privado: crea el directorio y archivo de log si no existen.
     * Inicializa el PrintWriter en modo append.
     *
     * @throws IOException si hay error de E/S al crear los recursos
     */
    private LoggerApocalipsis() throws IOException {
        String ruta = "C:\\LogsProgramacion\\apocalipsis.txt";
        File carpeta = new File("C:\\LogsProgramacion");
        // Crea directorio si no existe
        if (!carpeta.exists()) {
            carpeta.mkdirs();
        }
        System.out.println("Guardando logs en: " + new File(ruta).getAbsolutePath());
        // El true en FileWriter habilita append; el auto-flush del PrintWriter asegura escritura inmediata
        writer = new PrintWriter(new FileWriter(ruta, true), true);
    }

    /**
     * Obtiene la instancia singleton de LoggerApocalipsis.
     * Sincronizado para evitar instanciación múltiple en entornos concurrentes.
     *
     * @return instancia única de LoggerApocalipsis
     * @throws IOException si hay error al instanciar por primera vez
     */
    public static synchronized LoggerApocalipsis getInstance() throws IOException {
        if (instancia == null) {
            instancia = new LoggerApocalipsis();
        }
        return instancia;
    }

    /**
     * Registra un evento en el log con timestamp.
     * Método sincronizado para garantizar acceso exclusivo al writer.
     *
     * @param evento cadena de texto describiendo el evento a loguear
     */
    public synchronized void log(String evento) {
        // Formato de fecha y hora para cada entrada
        String ts = LocalDateTime.now().format(FORMATTER);
        writer.println(ts + " - " + evento);
    }
}