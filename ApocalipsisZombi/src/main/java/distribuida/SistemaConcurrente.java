/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package distribuida;

import concurrente.AreaInsegura;
import concurrente.Comedor;
import concurrente.ControladorGUI;
import concurrente.GestorPausa;
import concurrente.Humano;
import concurrente.LoggerApocalipsis;
import concurrente.Tunel;
import concurrente.VentanaPrincipal;
import concurrente.Zombi;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Facade que encapsula la lógica de arranque, control y consulta de la simulación concurrente.
 * Se encarga de crear hilos de humanos y zombis, gestionar pausas, log y exponer datos.
 *
 * Autor: César
 */
public class SistemaConcurrente {
    // Constante con el número total de humanos a generar
    public static final int TOTAL_HUMANOS = 10000;

    // Listas de recursos y entidades
    private final List<Tunel> tuneles = new ArrayList<>();
    private final List<AreaInsegura> areasInseguras = new ArrayList<>();
    private final List<Humano> humanos = Collections.synchronizedList(new ArrayList<>());
    private final List<Zombi> zombis = Collections.synchronizedList(new ArrayList<>());
    private final List<Humano> humanosMuertos = Collections.synchronizedList(new ArrayList<>());

    // Recursos compartidos
    private final Comedor comedor = new Comedor();
    private final ScheduledExecutorService creador = Executors.newScheduledThreadPool(1);
    private final List<ScheduledFuture<?>> tareasCreacion = new CopyOnWriteArrayList<>();
    private List<CyclicBarrier> barreras;
    private List<Semaphore> semaforos;
    private int proximoHumano = 1;
    
    // Singleton
    private static SistemaConcurrente instancia;

    /**
     * Inicializa túneles, áreas inseguras, barreras y lanza las ventanas GUI.
     */
    public SistemaConcurrente() {
        instancia = this;
        // Crear 4 túneles
        String[] nombresTuneles = {"Túnel Norte", "Túnel Este", "Túnel Sur", "Túnel Oeste"};
        for (String nombre: nombresTuneles) {
            tuneles.add(new Tunel(nombre));
        }
        // Crear 4 áreas inseguras
        List<String> puntos = Arrays.asList("Norte", "Este", "Sur", "Oeste");
        for (int i = 0; i < puntos.size(); i++) {
            areasInseguras.add(new AreaInsegura("Área " + puntos.get(i)));
        }
        // Crear barreras de 3 para cada túnel con acción de log
        barreras = new ArrayList<>();
        for (Tunel t: tuneles) {
            barreras.add(new CyclicBarrier(3, () -> {
                try {
                    String msg = String.format("GRUPO de 3 humanos formado para %s", t.getName());
                    LoggerApocalipsis.getInstance().log(msg);
                    System.out.println(msg);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }));
        }
        // Crear semáforos para cada túnel
        semaforos = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            semaforos.add(new Semaphore(3, true));
        }
        // Iniciar GUI local en EDT
        javax.swing.SwingUtilities.invokeLater(() -> {
            VentanaPrincipal vp = new VentanaPrincipal();
            vp.setVisible(true);
            ControladorGUI.getInstance().registrarPaneles(
                vp.getPanelZonaComun(), vp.getPanelDescanso(), vp.getPanelComedor(),
                vp.getPanelTunelesEntrada().toArray(new javax.swing.JTextArea[0]),
                vp.getPanelTunelesSalida().toArray(new javax.swing.JTextArea[0]),
                vp.getPanelTuneles().toArray(new javax.swing.JTextField[0]),
                vp.getPanelAreasInseguras().toArray(new javax.swing.JTextArea[0]),
                vp.getPanelZombiAreasInseguras().toArray(new javax.swing.JTextArea[0]),
                vp.getTextoCantidadComida()
            );
        });
        // Iniciar GUI remota Parte2
        javax.swing.SwingUtilities.invokeLater(() -> {
            VentanaParte2 v2 = new VentanaParte2();
            v2.setVisible(true);
        });
    }

    /**
     * Devuelve la instancia singleton.
     */
    public static SistemaConcurrente getInstance() {
        return instancia;
    }

    /**
     * Registra un humano como muerto y lo añade a la lista.
     */
    public synchronized void registrarHumanoMuerto(Humano h) {
        if (!humanosMuertos.contains(h)) {
            humanosMuertos.add(h);
            System.out.println("Humano registrado como muerto: " + h.getName() + " - Total muertos: " + humanosMuertos.size());
        }
    }

    /**
     * Inicia la simulación: lanza paciente cero y programa creación de humanos.
     */
    public void start() {
        // Paciente cero
        Zombi paciente = new Zombi(0, areasInseguras);
        zombis.add(paciente);
        paciente.start();
        // Programar creación escalonada
        programarSiguienteHumano();
        // Observador de pausa para detener/reanudar creación
        Thread observador = new Thread(() -> {
            boolean prev = false;
            while (true) {
                boolean actual = GestorPausa.getInstancia().estaPausado();
                if (actual != prev) {
                    prev = actual;
                    if (actual) {
                        tareasCreacion.forEach(t -> t.cancel(false));
                        tareasCreacion.clear();
                    } else {
                        programarSiguienteHumano();
                    }
                }
                try { Thread.sleep(100); } catch (InterruptedException e) { break; }
            }
        });
        observador.setDaemon(true);
        observador.start();
    }

    /**
     * Programa la creación de un humano en intervalo aleatorio y la siguiente.
     */
    private void programarSiguienteHumano() {
        if (proximoHumano > TOTAL_HUMANOS) return;
        int id = proximoHumano++;
        int delay = 500 + (int)(Math.random() * 1500);
        ScheduledFuture<?> tarea = creador.schedule(() -> {
            if (!GestorPausa.getInstancia().estaPausado()) {
                Humano h = new Humano(id, tuneles, barreras, areasInseguras, comedor, semaforos);
                humanos.add(h);
                h.start();
                programarSiguienteHumano();
            }
        }, delay, TimeUnit.MILLISECONDS);
        tareasCreacion.add(tarea);
    }

    // ----- Métodos de consulta para RMI -----

    /**
     * Humanos actualmente en el refugio (vivos no en túneles ni áreas).
     */
    public int getHumanosEnRefugio() {
        int vivos = humanos.size() - humanosMuertos.size();
        int enTunel = tuneles.stream().mapToInt(Tunel::getCountHumanosCruzando).sum();
        int enArea = areasInseguras.stream().mapToInt(AreaInsegura::getCountHumano).sum();
        return vivos - enTunel - enArea;
    }

    /**
     * Conteo de humanos cruzando en cada túnel.
     */
    public Map<Integer,Integer> getConteoHumanosPorTunel() {
        Map<Integer,Integer> m = new HashMap<>();
        for (int i=0; i<tuneles.size(); i++) {
            m.put(i, tuneles.get(i).getCountHumanosCruzando());
        }
        return m;
    }

    /** Conteo de humanos en cada área insegura. */
    public Map<Integer,Integer> getConteoHumanosPorAreaInsegura() {
        Map<Integer,Integer> m = new HashMap<>();
        for (int i=0; i<areasInseguras.size(); i++) {
            m.put(i, areasInseguras.get(i).getCountHumano());
        }
        return m;
    }

    /** Conteo de zombis en cada área insegura. */
    public Map<Integer,Integer> getConteoZombisPorAreaInsegura() {
        Map<Integer,Integer> m = new HashMap<>();
        for (int i=0; i<areasInseguras.size(); i++) {
            m.put(i, areasInseguras.get(i).getCountZombi());
        }
        return m;
    }

    /** Top N zombis más letales (por muertes). */
    public List<ZombiInfo> getTopZombisLetales(int n) {
        return zombis.stream()
            .sorted(Comparator.comparingInt(Zombi::getMuertes).reversed())
            .limit(n)
            .map(z -> new ZombiInfo(z.getName(), z.getMuertes()))
            .toList();
    }

    /** Pausa la simulación global. */
    public void pausarSimulacion() {
        GestorPausa.getInstancia().setPausado(true);
    }

    /** Reanuda la simulación global. */
    public void reanudarSimulacion() {
        GestorPausa.getInstancia().setPausado(false);
    }

    /**
     * Registra un nuevo zombi en la lista (renacimiento).
     */
    public synchronized void registrarZombi(Zombi z) {
        zombis.add(z);
        System.out.println("Zombi registrado en el sistema: " + z.getName() + " - Total zombis: " + zombis.size());
    }

    /**
     * Obtiene un zombi por su id de hilo, o null si no existe.
     */
    public synchronized Zombi getZombiPorId(String id) {
        for (Zombi z: zombis) {
            if (z.getName().equals(id)) return z;
        }
        return null;
    }

    /**
     * Devuelve una copia de la lista de túneles para consultas externas.
     */
    public List<Tunel> getTuneles() {
        return new ArrayList<>(tuneles);
    }
}
