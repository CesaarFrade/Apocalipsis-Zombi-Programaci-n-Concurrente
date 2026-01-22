/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Main.java to edit this template
 */
package concurrente;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 *
 * @author César
 */
public class ApocalipsisZombi {
    public static final int TOTAL_HUMANOS = 10000;
    private static ScheduledExecutorService creador;
    private static List<ScheduledFuture<?>> tareasCreacion = new ArrayList<>();
    private static int proximoHumano = 1;
    
    public static void main(String[] args) {
        try {
            LoggerApocalipsis.getInstance().log("PRUEBA: el logger funciona correctamente");
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 1) Crear túneles
        String[] nombresTuneles = { "Túnel Norte", "Túnel Este", "Túnel Sur", "Túnel Oeste" };
        List<Tunel> tuneles = new ArrayList<>();
        for (String nombre : nombresTuneles) {
            tuneles.add(new Tunel(nombre));
        }

        // 2) Crear áreas inseguras
        List<AreaInsegura> areas = new ArrayList<>();
        List<String> puntosCardinales = Arrays.asList("Norte", "Este", "Sur", "Oeste");
        for (int i = 0; i <= 3; i++) {
            areas.add(new AreaInsegura("Área " + puntosCardinales.get(i)));
        }

        // 3) Crear barreras por túnel (grupo de 3)
        List<CyclicBarrier> barreras = new ArrayList<>();
        for (int i = 0; i < tuneles.size(); i++) {
            final Tunel tunel = tuneles.get(i);
            CyclicBarrier cb = new CyclicBarrier(3, () -> {
                try {
                    String msg = String.format(
                        "GRUPO de 3 humanos formado para %s", 
                        tunel.getName()
                    );
                    LoggerApocalipsis.getInstance().log(msg);
                    System.out.println(msg);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            });
            barreras.add(cb);
        }
        // Crear semáforos para cada túnel
        List<Semaphore> semaforos = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            semaforos.add(new Semaphore(3, true));
        }

        // 4) Iniciar la interfaz gráfica
        javax.swing.SwingUtilities.invokeLater(() -> {
            VentanaPrincipal ventana = new VentanaPrincipal();
            ventana.setVisible(true);
            ControladorGUI controlador = ControladorGUI.getInstance();
            JTextArea areaZonaComun = ventana.getPanelZonaComun();
            JTextArea areaDescanso = ventana.getPanelDescanso();
            JTextArea areaComedor = ventana.getPanelComedor();
            List<JTextArea> listaTunelesDesdeRefugio = ventana.getPanelTunelesEntrada();
            List<JTextArea> listaTunelesDesdeZonaInsegura = ventana.getPanelTunelesSalida();
            List<JTextField> listaTuneles = ventana.getPanelTuneles();
            List<JTextArea> listaZonasInseguras = ventana.getPanelAreasInseguras();
            List<JTextArea> listaZonasInsegurasZombis = ventana.getPanelZombiAreasInseguras();
            JTextField textoCantidadComida = ventana.getTextoCantidadComida();
            
            JTextArea[] tunelesDesdeRefugio = listaTunelesDesdeRefugio.toArray(new JTextArea[0]);
            JTextArea[] tunelesDesdeZonaInsegura = listaTunelesDesdeZonaInsegura.toArray(new JTextArea[0]);
            JTextField[] tuneles1 = listaTuneles.toArray(new JTextField[0]);
            JTextArea[] zonasInseguras = listaZonasInseguras.toArray(new JTextArea[0]);
            JTextArea[] zonasInsegurasZombis = listaZonasInsegurasZombis.toArray(new JTextArea[0]);
            
            controlador.registrarPaneles(
                areaZonaComun,
                areaDescanso,
                areaComedor,
                tunelesDesdeRefugio,
                tunelesDesdeZonaInsegura,
                tuneles1,
                zonasInseguras,
                zonasInsegurasZombis,
                textoCantidadComida
            );
        });

        // 5) Lanzar paciente cero (zombi Z0000)
        Zombi pacienteCero = new Zombi(0, areas);
        pacienteCero.start();

        // 6) Crear humanos escalonadamente con control de pausa
        creador = Executors.newScheduledThreadPool(1);
        final Comedor comedor = new Comedor();
        
        // Iniciar el proceso de creación de humanos
        programarSiguienteHumano(tuneles, barreras, areas, comedor, semaforos);
        
        // 7) Registrar un observador de pausa para controlar la creación de humanos
        Thread observadorPausa = new Thread(() -> {
            boolean pausaAnterior = false;
            while (true) {
                boolean pausaActual = GestorPausa.getInstancia().estaPausado();
                
                // Si cambia el estado de pausa
                if (pausaAnterior != pausaActual) {
                    pausaAnterior = pausaActual;
                    
                    if (pausaActual) {
                        // Cancelar todas las tareas pendientes cuando se pausa
                        System.out.println("Cancelando creación de nuevos humanos durante pausa");
                        for (ScheduledFuture<?> tarea : tareasCreacion) {
                            tarea.cancel(false);
                        }
                        tareasCreacion.clear();
                    } else {
                        // Reanudar la creación de humanos cuando se despausa
                        System.out.println("Reanudando creación de humanos");
                        programarSiguienteHumano(tuneles, barreras, areas, comedor, semaforos);
                    }
                }
                
                try {
                    Thread.sleep(100); // Verificar cada 100ms
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        });
        observadorPausa.setDaemon(true);
        observadorPausa.start();
    }
    
    /**
     * Programa la creación del siguiente humano y continúa con los siguientes
     */
    private static void programarSiguienteHumano(
            List<Tunel> tuneles, 
            List<CyclicBarrier> barreras, 
            List<AreaInsegura> areas, 
            Comedor comedor, List<Semaphore> semaforos) {
        
        if (proximoHumano > TOTAL_HUMANOS) {
            return; // Ya se han creado todos los humanos
        }
        
        final int numero = proximoHumano++;
        int delay = (int) (500 + Math.random() * 1500); // Entre 0.5 y 2 segundos
        
        ScheduledFuture<?> tarea = creador.schedule(() -> {
            // Verificar si está pausado antes de crear el humano
            if (!GestorPausa.getInstancia().estaPausado()) {
                Humano h = new Humano(
                    numero,
                    tuneles,
                    barreras,
                    areas,
                    comedor,
                    semaforos
                );
                h.start();
                
                // Programar el siguiente humano solo si no estamos pausados
                if (!GestorPausa.getInstancia().estaPausado()) {
                    programarSiguienteHumano(tuneles, barreras, areas, comedor, semaforos);
                }
            }
        }, delay, TimeUnit.MILLISECONDS);
        
        tareasCreacion.add(tarea);
    }
}


