package concurrente;


import java.io.IOException;
import java.util.List;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import distribuida.SistemaConcurrente;
import java.util.concurrent.Semaphore;

/**
 * Representa un humano en la simulación de apocalipsis zombi.
 * Cada Humano corre en su propio hilo y ejecuta su ciclo de vida completo.
 * 
 * Durante su vida, un humano alterna entre zonas del refugio, se aventura al exterior,
 * recolecta comida, interactúa con túneles y barreras, y puede ser atacado por zombis.
 * 
 * Este objeto gestiona tanto su comportamiento interno como su interacción con la GUI
 * y la lógica concurrente de túneles, zonas y sincronización.
 */
public class Humano extends Thread {
    /**
     * Identificador único del humano, formateado como H0001, H0002, etc.
     * Se utiliza para nombrar el hilo y para referenciarlo en la GUI y el log.
     */
    private final String id;

    /**
     * Estado actual del humano: "vivo" o "muerto".
     * Controla la ejecución del bucle principal en run().
     */
    private String estado = "vivo";

    /**
     * Lista de túneles disponibles para explorar.
     * Cada entrada corresponde a un túnel con su propia barrera y área insegura.
     */
    private final List<Tunel> tuneles;

    /**
     * Barreras que sincronizan grupos de 3 humanos por túnel.
     * Cada túnel tiene su CyclicBarrier asociado.
     */
    private final List<CyclicBarrier> barreras;

    /**
     * Áreas inseguras correspondientes a cada túnel.
     * Donde los humanos recolectan comida y pueden ser atacados.
     */
    private final List<AreaInsegura> areasInseguras;

    /**
     * Indica si el humano ha sido herido (marcado) y necesita recuperación adicional.
     * Se usa tras un ataque fallido de defensa.
     */
    private boolean marcado = false;

    /**
     * Cantidad de comida recolectada en la última salida.
     * Se deposita en el comedor al regresar.
     */
    private int comidaRecolectada = 0;

    /**
     * Área insegura en la que se encuentra actualmente el humano.
     * Asignada antes de entrar y liberada al salir.
     */
    private AreaInsegura areaActual;

    /**
     * Referencia al comedor para depositar y tomar comida en el refugio.
     * Gestor centralizado de raciones.
     */
    private Comedor comedor;

    /**
     * Cerrojo de sincronización usado cuando el humano está siendo atacado.
     */
    private final Object lock = new Object();

    /**
     * Flag de protección frente a múltiples ataques simultáneos.
     * Solo un ataque puede estar activo en un momento dado.
     */
    private volatile boolean siendoAtacado = false;

    /**
     * Indica si el humano es temporalmente invulnerable (por ejemplo, en transición de túneles).
     */
    private boolean invulnerable = false;

    /**
     * Semáforos por túnel para controlar el acceso FIFO a la barrera de entrada.
     */
    private List<Semaphore> turnos;

    /**
     * Constructor del humano.
     *
     * @param numeroHumano Número entre 1 y 9999 para generar el id (H0001...H9999).
     * @param tuneles Lista de túneles compartidos.
     * @param barreras Lista de barreras (CyclicBarrier) para cada túnel.
     * @param areasInseguras Lista de áreas inseguras asociadas a cada túnel.
     * @param comedor Objeto Comedor compartido para gestionar la comida.
     * @param turnos Lista de semáforos por túnel para acceso ordenado a la barrera.
     * @throws IllegalArgumentException si numeroHumano no está en el rango válido.
     */
    public Humano(int numeroHumano,
                  List<Tunel> tuneles,
                  List<CyclicBarrier> barreras,
                  List<AreaInsegura> areasInseguras,
                  Comedor comedor,
                  List<Semaphore> turnos) {
        if (numeroHumano < 1 || numeroHumano > 9999) {
            throw new IllegalArgumentException("Número de humano no válido");
        }
        this.id = String.format("H%04d", numeroHumano);
        setName(id);
        this.tuneles = tuneles;
        this.barreras = barreras;
        this.areasInseguras = areasInseguras;
        this.comedor = comedor;
        this.turnos = turnos;
    }

    /**
     * Establece el área actual en la que se encuentra el humano.
     * @param area Área insegura activa.
     */
    public void setAreaActual(AreaInsegura area) {
        this.areaActual = area;
    }

    /**
     * Devuelve el área insegura actual del humano.
     * @return Referencia a AreaInsegura o null.
     */
    public AreaInsegura getArea() {
        return areaActual;
    }

    /**
     * Método utilizado por un zombi para intentar atacar a este humano.
     * Devuelve true solo si el humano está vivo, no está siendo atacado y no es invulnerable.
     * @return true si el ataque puede proceder.
     */
    public boolean intentarAtacar() {
        synchronized (lock) {
            if (!"vivo".equals(estado) || siendoAtacado || invulnerable) {
                return false;
            }
            siendoAtacado = true;
            return true;
        }
    }

    /**
     * Finaliza el estado de ataque (lo invoca el zombi tras atacar).
     */
    public void finalizarAtaque() {
        synchronized (lock) {
            siendoAtacado = false;
        }
    }

    /**
     * Devuelve true si el humano está en estado "vivo".
     * @return true si vivo.
     */
    public boolean estaVivo() {
        return "vivo".equals(estado);
    }

    /**
    * Ciclo de vida del humano durante la simulación.
    * 
    * Mientras el humano esté vivo, ejecuta las siguientes etapas repetidamente:
    * 
    * 1. Zona común (inicio de ronda).
    * 2. Selección aleatoria de un túnel y área insegura.
    * 3. Sincronización con otros 2 humanos mediante una CyclicBarrier.
    * 4. Cruce del túnel hacia el exterior (área insegura).
    * 5. Recolección de comida y posible ataque zombi.
    * 6. Retorno al refugio a través del túnel.
     * 7. Descanso y comida.
    * 
    * El ciclo se detiene si el humano muere o se interrumpe el hilo.
    */
    @Override
    public void run() {
        logEvento(id + " ha llegado a la simulación");

        while ("vivo".equals(estado)) {
            invulnerable = false;

            try {
                // Pausa global (si está activada)
                GestorPausa.getInstancia().esperarSiPausado();
                if (!"vivo".equals(estado)) break;

                Tunel tunel = null;
                CyclicBarrier barrera = null;

                // --- ZONA COMÚN ---
                logEvento(id + " accede a ZONA_COMUN");
                System.out.println(id + " accede a ZONA_COMUN");
                ControladorGUI.getInstance().moverHumanoAZona("ZONA_COMUN", id);
                long tiempo = 1000 + (long)(Math.random() * 1000);
                GestorPausa.getInstancia().dormirPausable(tiempo);
                if (!"vivo".equals(estado)) break;

                // --- SELECCIÓN DE TÚNEL Y BARRERA ---
                GestorPausa.getInstancia().esperarSiPausado();
                if (!"vivo".equals(estado)) break;

                // Selección aleatoria del túnel y su barrera
                int idx = (int)(Math.random() * tuneles.size());
                tunel = tuneles.get(idx);
                barrera = barreras.get(idx);

                // Nombre para visualización gráfica
                String[] nombresTunelesEntrada = {
                    "TUNEL_NORTE_ENTRADA", "TUNEL_EST_ENTRADA",
                    "TUNEL_SUR_ENTRADA",   "TUNEL_OESTE_ENTRADA"
                };

                logEvento(id + " llega a la puerta del " + tunel.getName());
                logEvento(id + " esperando en barrera para " + tunel.getName());

                // 1) Pido acceso al grupo de 3 mediante semáforo
                turnos.get(idx).acquire();

                // 2) Movimiento gráfico al túnel de entrada
                ControladorGUI.getInstance().moverHumanoAZona(nombresTunelesEntrada[idx], id);

                // 3) Sincronización con el grupo de 3
                barrera.await();
                if (!"vivo".equals(estado)) break;

                logEvento(id + " barrera superada en " + tunel.getName());

                // --- ENTRADA A ÁREA INSEGURA ---
                GestorPausa.getInstancia().esperarSiPausado();
                if (!"vivo".equals(estado)) break;

                // Cruce del túnel
                tunel.entradaDesdeRefugio(this);

                logEvento(id + " atraviesa " + tunel.getName() + " hacia área insegura");
                ControladorGUI.getInstance().moverHumanoAZona("AREA_INSEGURA_" + (idx + 1), id);

                // Registro en el área insegura
                AreaInsegura area = areasInseguras.get(idx);
                area.entrarHumano(this);
                setAreaActual(area);

                // Breve tiempo invulnerable al llegar al exterior
                invulnerable = true;
                barrera.await(); // sincronización secundaria
                invulnerable = false;

                logEvento(id + " entra en zona insegura " + area.getNombre());

                // 4) Libero el permiso del semáforo para que otros puedan entrar
                turnos.get(idx).release();

                // Simulación de recolección de comida
                comidaRecolectada = 2;
                long esperaZona = 3000 + (long)(Math.random() * 2000);
                GestorPausa.getInstancia().dormirPausable(esperaZona);
                if (!"vivo".equals(estado)) {
                    area.salirHumano(this); // limpieza si muere en zona
                    break;
                }

                // --- SALIDA DEL ÁREA ---
                logEvento(id + " sale de zona insegura " + area.getNombre()
                          + " con comida = " + comidaRecolectada);
                invulnerable = true;

                // Movimiento gráfico hacia túnel de salida
                String[] nombresTunelesSalida = {
                    "TUNEL_NORTE_SALIDA", "TUNEL_EST_SALIDA",
                    "TUNEL_SUR_SALIDA",   "TUNEL_OESTE_SALIDA"
                };
                ControladorGUI.getInstance().moverHumanoAZona(nombresTunelesSalida[idx], id);

                // Cruzo el túnel de vuelta
                tunel.entradaDesdeZonaInsegura(this);

                // Una vez dentro del refugio
                logEvento(id + " atraviesa " + tunel.getName() + " hacia refugio");

                // Salgo oficialmente del área insegura
                area.salirHumano(this);
                setAreaActual(null);

                // --- COMEDOR Y DESCANSO ---
                if (!"vivo".equals(estado)) break;

                // Deposito la comida recolectada
                if (comidaRecolectada != 0) {
                    comedor.depositar(comidaRecolectada);
                    ControladorGUI.getInstance().incrementarComida(comidaRecolectada);
                    logEvento(id + " deposita " + comidaRecolectada + " piezas de comida");
                    comidaRecolectada = 0;
                }

                // Simulo tiempo de descanso
                logEvento(id + " entra en ZONA_DESCANSO");
                long esperaDescanso = 2000 + (long)(Math.random() * 2000);
                GestorPausa.getInstancia().dormirPausable(esperaDescanso);
                if (!"vivo".equals(estado)) break;

                // Simulo tiempo en el comedor
                logEvento(id + " entra en COMEDOR");
                ControladorGUI.getInstance().moverHumanoAZona("ZONA_COMEDOR", id);
                long esperaComer = 3000 + (long)(Math.random() * 2000);
                GestorPausa.getInstancia().dormirPausable(esperaComer);
                if (!"vivo".equals(estado)) break;
                sleep(esperaComer);

                ControladorGUI.getInstance().decrementarComida();
                logEvento(id + " acaba de comer");
                logEvento(id + " sale de COMEDOR");

                // Si estaba herido, simula recuperación
                if (marcado) {
                    logEvento(id + " se recupera de heridas en ZONA_DESCANSO");
                    ControladorGUI.getInstance().moverHumanoAZona("ZONA_DESCANSO", id);
                    long esperaRecup = 3000 + (long)(Math.random() * 2000);
                    GestorPausa.getInstancia().dormirPausable(esperaRecup);
                    if (!"vivo".equals(estado)) break;
                    marcado = false;
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (BrokenBarrierException e) {
                String err = id + " detecta barrera rota";
                logEvento(err);
                System.out.println(err);
            }
        }
    }

    /**
     * Marca al humano como herido, obligándolo a recuperarse más tarde.
     */
    public void marcar() {
        this.marcado = true;
    }

    /**
     * Registra un evento en el log compartido apocalipsis.txt.
     * @param evento Mensaje a registrar.
     */
    private void logEvento(String evento) {
        try {
            LoggerApocalipsis.getInstance().log(evento);
        } catch (IOException e) {
            e.printStackTrace(); // Fallback en consola si falla el log
        }
    }

    /**
     * Devuelve el identificador de este humano (ej. H0023).
     * @return String con el id.
     */
    public String getHumanId() {
        return id;
    }

    /**
     * Devuelve el estado actual del humano ("vivo" o "muerto").
     * @return Cadena con el estado.
     */
    public String estadoHumano(){
        return estado;
    }

    /**
     * Mata al humano: cambia el estado, lo registra en el sistema y detiene su ejecución.
     */
    public void morir() {
        this.estado = "muerto";
        if (SistemaConcurrente.getInstance() != null) {
            SistemaConcurrente.getInstance().registrarHumanoMuerto(this);
        }
        interrupt();
    }

    /**
     * Indica si el humano está marcado (herido) y necesita recuperación.
     * @return true si marcado.
     */
    public boolean isMarcado() {
        return this.marcado;
    }

    /**
     * Método auxiliar que simula que el humano regresa al refugio sin haber recolectado comida.
     * Se puede invocar tras un ataque exitoso.
     */
    public void volverAlRefugio() {
        this.comidaRecolectada = 0;
        System.out.println(id + " vuelve al refugio sin comida.");
    }
}

