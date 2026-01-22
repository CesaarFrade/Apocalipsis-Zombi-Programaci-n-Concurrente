package concurrente;

import distribuida.SistemaConcurrente;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Representa un área insegura donde humanos y zombis interactúan.
 * Permite la entrada y salida de entidades, contabilizando y ofreciendo
 * información de estado para ataques y estadísticas.
 */
public class AreaInsegura {
    // Lista thread-safe de humanos presentes en el área
    private final CopyOnWriteArrayList<Humano> humanos = new CopyOnWriteArrayList<>();
    // Lista thread-safe de zombis presentes en el área
    private final CopyOnWriteArrayList<Zombi> zombis = new CopyOnWriteArrayList<>();
    // Cerrojo para proteger operaciones que modifican las listas y contadores
    private final Lock lock = new ReentrantLock();
    // Nombre descriptivo del área (p.ej. "Área Insegura 1")
    private final String nombre;
    // Contador atómico del número de humanos (incluye vivos)
    private final AtomicInteger contadorHumanos = new AtomicInteger(0);
    // Contador atómico del número de zombis
    private final AtomicInteger contadorZombis = new AtomicInteger(0);

    /**
     * Constructor del área insegura con un nombre dado para referencia y GUI.
     */
    public AreaInsegura(String nombre) {
        this.nombre = nombre;
    }

    /**
     * Lógica para que un humano entre al área insegura.
     * Incrementa contador y añade a la lista con lock para consistencia.
     */
    public void entrarHumano(Humano h) {
        lock.lock();
        try {
            humanos.add(h);
            contadorHumanos.incrementAndGet();
            System.out.println(h.getName() + " ha entrado en " + nombre);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Lógica para que un humano salga del área insegura.
     * Decrementa contador solo si estaba presente.
     */
    public void salirHumano(Humano h) {
        lock.lock();
        try {
            if (humanos.remove(h)) {
                contadorHumanos.decrementAndGet();
            }
            System.out.println(h.getName() + " ha salido de " + nombre);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Lógica para que un zombi entre al área insegura.
     */
    public void entrarZombi(Zombi z) {
        lock.lock();
        try {
            zombis.add(z);
            contadorZombis.incrementAndGet();
            System.out.println(z.getName() + " ha entrado en " + nombre);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Lógica para que un zombi salga del área insegura.
     */
    public void salirZombi(Zombi z) {
        lock.lock();
        try {
            if (zombis.remove(z)) {
                contadorZombis.decrementAndGet();
            }
            System.out.println(z.getName() + " ha salido de " + nombre);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Obtiene copia de los humanos presentes, para selección de objetivos.
     * Usa lock para evitar modificación concurrente durante la copia.
     */
    public List<Humano> getObjetivosDisponibles() {
        lock.lock();
        try {
            return new ArrayList<>(humanos);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Cuenta de humanos vivos y no cruzando algún túnel.
     * Recorre la lista y filtra según estado y cruce.
     */
    public int getCountHumano() {
        lock.lock();
        try {
            int humanosVivos = 0;
            for (Humano h : humanos) {
                if (h.estadoHumano().equals("vivo") && !estaHumanoCruzandoAlgunTunel(h)) {
                    humanosVivos++;
                }
            }
            return humanosVivos;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Método auxiliar: verifica si un humano está cruzando en cualquier túnel.
     * Utiliza el sistema concurrente para obtener la lista de túneles.
     */
    private boolean estaHumanoCruzandoAlgunTunel(Humano h) {
        List<Tunel> tuneles = SistemaConcurrente.getInstance().getTuneles();
        for (Tunel tunel : tuneles) {
            if (tunel.getCurrent() == h) {
                return true;
            }
        }
        return false;
    }

    /**
     * Cuenta de zombis actuales en el área.
     */
    public int getCountZombi() {
        return contadorZombis.get();
    }

    /**
     * Selecciona y devuelve un humano aleatorio de la lista, o null si vacío.
     */
    public Humano obtenerHumanoAleatorio() {
        if (contadorHumanos.get() == 0) {
            return null;
        }
        int idx = (int) (Math.random() * humanos.size());
        return humanos.get(idx);
    }

    /**
     * Nombre descriptivo del área insegura.
     */
    public String getNombre() {
        return nombre;
    }
}
