package concurrente;

import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * La clase Tunel representa un recurso compartido usado por humanos
 * para cruzar entre el refugio y las áreas inseguras durante la simulación.
 * 
 * Cada túnel permite un único humano en tránsito a la vez, controla el acceso
 * concurrente mediante un `ReentrantLock` con condiciones separadas para entrada
 * (desde refugio) y salida (desde zona insegura), y da prioridad a los humanos
 * que salen de las zonas inseguras.
 */
public class Tunel {
    // Nombre del túnel (ej. "Túnel Norte")
    private final String name;

    // Cerrojo justo para garantizar orden FIFO y evitar inanición
    private final ReentrantLock mutex = new ReentrantLock(true);

    // Condiciones de entrada y salida
    private final Condition condEnter = mutex.newCondition();
    private final Condition condExit  = mutex.newCondition();

    // Colas FIFO para gestionar la espera de humanos
    private final Queue<Humano> waitQueueEnter = new LinkedList<>();
    private final Queue<Humano> waitQueueExit  = new LinkedList<>();

    // Estado del túnel
    private Humano current = null;     // Humano cruzando actualmente
    private boolean inUse = false;     // Túnel reservado

    // Nombre de identificador de GUI (ej. "TUNEL_NORTE")
    private final String nombreTunelInterfaz;

    // Tiempo máximo que un hilo espera en condición (evita espera infinita)
    private static final long WAIT_TIMEOUT = 2000;

    /**
     * Constructor: inicializa el túnel con nombre y mapeo a la interfaz.
     * 
     * @param name Nombre lógico del túnel.
     */
    public Tunel(String name) {
        this.name = name;
        switch(name) {
            case "Túnel Norte":
                nombreTunelInterfaz = "TUNEL_NORTE";
                break;
            case "Túnel Este":
                nombreTunelInterfaz = "TUNEL_EST";
                break;
            case "Túnel Sur":
                nombreTunelInterfaz = "TUNEL_SUR";
                break;
            case "Túnel Oeste":
                nombreTunelInterfaz = "TUNEL_OESTE";
                break;
            default:
                nombreTunelInterfaz = "TUNEL_" + name;
        }
    }

    /**
     * Devuelve el nombre lógico del túnel.
     */
    public String getName() {
        return name;
    }

    /**
     * Método de acceso desde el refugio hacia una zona insegura.
     * Respeta prioridad a humanos que regresan desde el exterior.
     * 
     * @param h Humano que desea cruzar.
     * @throws InterruptedException si el hilo es interrumpido.
     */
    public void entradaDesdeRefugio(Humano h) throws InterruptedException {
        if (!h.estaVivo()) return;

        mutex.lock();
        try {
            waitQueueEnter.offer(h);
            while (true) {
                if (!h.estaVivo()) {
                    waitQueueEnter.remove(h);
                    condEnter.signalAll();
                    return;
                }

                // Prioridad: solo entra si el túnel está libre,
                // es su turno en la cola y no hay salidas vivas esperando
                boolean puedeEntrar = !inUse
                                   && waitQueueEnter.peek() == h
                                   && !hayVivos(waitQueueExit);

                if (puedeEntrar) break;

                condEnter.await(WAIT_TIMEOUT, TimeUnit.MILLISECONDS);
            }

            waitQueueEnter.poll();
            inUse = true;
            current = h;
        } finally {
            mutex.unlock();
        }

        try {
            ControladorGUI.getInstance().moverHumanoAZona(nombreTunelInterfaz, h.getHumanId());
            GestorPausa.getInstancia().dormirPausable(1000);
        } finally {
            mutex.lock();
            try {
                inUse = false;
                current = null;

                // Limpieza de la cola de salida y señalización según prioridad
                waitQueueExit.removeIf(h2 -> !h2.estaVivo());

                boolean haySalidasVivas = waitQueueExit.stream().anyMatch(Humano::estaVivo);
                if (haySalidasVivas) {
                    condExit.signal();
                } else {
                    condEnter.signalAll();
                }
            } finally {
                mutex.unlock();
            }
        }
    }

    /**
     * Método de acceso desde una zona insegura hacia el refugio.
     * Tiene prioridad sobre los humanos que quieren salir del refugio.
     * 
     * @param h Humano que desea regresar.
     * @throws InterruptedException si el hilo es interrumpido.
     */
    public void entradaDesdeZonaInsegura(Humano h) throws InterruptedException {
        if (!h.estaVivo()) return;

        mutex.lock();
        try {
            waitQueueExit.offer(h);
            while (true) {
                if (!h.estaVivo()) {
                    waitQueueExit.remove(h);
                    condExit.signalAll();
                    return;
                }

                if (!inUse && waitQueueExit.peek() == h) break;

                condExit.await(WAIT_TIMEOUT, TimeUnit.MILLISECONDS);
            }

            waitQueueExit.poll();
            inUse = true;
            current = h;
        } finally {
            mutex.unlock();
        }

        try {
            ControladorGUI.getInstance().moverHumanoAZona(nombreTunelInterfaz, h.getHumanId());
            GestorPausa.getInstancia().dormirPausable(1000);
        } finally {
            mutex.lock();
            try {
                inUse = false;
                current = null;

                waitQueueExit.removeIf(h2 -> !h2.estaVivo());

                boolean haySalidasVivas = waitQueueExit.stream().anyMatch(Humano::estaVivo);
                if (haySalidasVivas) {
                    condExit.signal();
                } else {
                    condEnter.signalAll();
                }
            } finally {
                // En este punto se asume que el humano ha llegado al refugio
                ControladorGUI.getInstance().moverHumanoAZona("ZONA_DESCANSO", h.getHumanId());
                mutex.unlock();
            }
        }
    }

    /**
     * Verifica si hay humanos vivos en la cola especificada.
     */
    private boolean hayVivos(Queue<Humano> cola) {
        return cola.stream().anyMatch(Humano::estaVivo);
    }

    /**
     * Verifica si un humano específico está vivo.
     */
    private boolean esHumanoVivo(Humano h) {
        return "vivo".equals(h.estadoHumano());
    }

    /**
     * Devuelve lista de humanos vivos esperando salir, sin incluir al que cruza.
     */
    public List<Humano> getHumanosEsperandoSalida() {
        mutex.lock();
        try {
            return waitQueueExit.stream()
                .filter(Humano::estaVivo)
                .filter(h -> h != current)
                .collect(Collectors.toList());
        } finally {
            mutex.unlock();
        }
    }

    /**
     * Devuelve lista de humanos vivos esperando entrar, sin incluir al que cruza.
     */
    public List<Humano> getHumanosEsperandoEntrada() {
        mutex.lock();
        try {
            return waitQueueEnter.stream()
                .filter(Humano::estaVivo)
                .filter(h -> h != current)
                .collect(Collectors.toList());
        } finally {
            mutex.unlock();
        }
    }

    /**
     * Devuelve el humano que cruza actualmente, o null si el túnel está libre.
     */
    public Humano getCurrent() {
        mutex.lock();
        try {
            return current;
        } finally {
            mutex.unlock();
        }
    }

    /**
     * Devuelve el total de humanos en espera o cruzando el túnel.
     */
    public int getTotalWaiting() {
        mutex.lock();
        try {
            int total = waitQueueEnter.size() + waitQueueExit.size();
            if (current != null) total++;
            return total;
        } finally {
            mutex.unlock();
        }
    }

    /**
     * Indica si el túnel está actualmente en uso (hay alguien cruzando).
     */
    public boolean isInUse() {
        mutex.lock();
        try {
            return inUse;
        } finally {
            mutex.unlock();
        }
    }

    /**
     * Devuelve 1 si alguien cruza actualmente el túnel, 0 en caso contrario.
     */
    public int getCountHumanosCruzando() {
        mutex.lock();
        try {
            return current != null ? 1 : 0;
        } finally {
            mutex.unlock();
        }
    }
}