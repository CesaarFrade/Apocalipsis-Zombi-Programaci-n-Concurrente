/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package concurrente;

import distribuida.SistemaConcurrente;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
/**
 * Zombi extiende Thread y simula el comportamiento de un zombi en áreas inseguras.
 * Deambula, ataca humanos y renace al matar.
 * 
 * Cada zombi se mueve entre áreas inseguras al azar, y si encuentra humanos vivos,
 * intenta atacarlos. Si el ataque tiene éxito, el humano muere y nace un nuevo zombi.
 * 
 * El ciclo de vida del zombi es infinito y continúa mientras no se interrumpa el hilo.
 * 
 * @author César
 */
public class Zombi extends Thread {

    /**
     * Identificador único del zombi, formateado como Z0000, Z0001, etc.
     */
    private final String id;

    /**
     * Lista de áreas inseguras donde el zombi puede deambular y atacar.
     */
    private final List<AreaInsegura> areasInseguras;

    /**
     * Contador de muertes realizadas por este zombi (para estadísticas).
     */
    private final AtomicInteger contadorMuertes = new AtomicInteger(0);

    /**
     * Área insegura actual asignada (solo se usa para renacimiento).
     */
    private AreaInsegura areaActual;

    /**
     * Referencia al sistema concurrente para registrar nuevos zombis.
     */
    private static SistemaConcurrente sistema;

    /**
     * Índice de la última área visitada, usado para evitar repetición inmediata.
     */
    private int areaActualIdx = -1;

    /**
     * Construye un zombi con su número y las áreas inseguras a explorar.
     * 
     * @param numeroZombi Número único del zombi (formato Zxxxx).
     * @param areasInseguras Lista de áreas inseguras disponibles.
     */
    public Zombi(int numeroZombi, List<AreaInsegura> areasInseguras) {
        this.id = String.format("Z%04d", numeroZombi);
        this.areasInseguras = areasInseguras;
        setName(id);
    }

    /**
     * Bucle infinito del comportamiento del zombi: entrar a un área insegura,
     * atacar si hay humanos, esperar si no, y luego salir y repetir.
     */
    @Override
    public void run() {
        AreaInsegura ultimaArea = null;
        int ultimaAreaIdx = -1;

        while (true) {
            try {
                // Pausa global activada
                GestorPausa.getInstancia().esperarSiPausado();
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }

            // Determina la siguiente área insegura a visitar
            AreaInsegura area;
            if (areaActual != null) {
                // En caso de renacimiento, reutiliza área asignada
                areaActualIdx = areasInseguras.indexOf(areaActual);
                area = areaActual;
                areaActual = null;
            } else {
                // Selecciona área aleatoria distinta a la anterior
                do {
                    areaActualIdx = (int) (Math.random() * areasInseguras.size());
                } while (areaActualIdx == ultimaAreaIdx && areasInseguras.size() > 1);
                area = areasInseguras.get(areaActualIdx);
            }

            // Entrada al área insegura
            String msgEntrar = id + " entra en " + area.getNombre();
            System.out.println(msgEntrar);
            try {
                LoggerApocalipsis.getInstance().log(msgEntrar);
            } catch (IOException ex) {
                Logger.getLogger(Zombi.class.getName()).log(Level.SEVERE, null, ex);
            }

            area.entrarZombi(this);
            ControladorGUI.getInstance().moverZombiAZona("AREA_INSEGURA_" + (areasInseguras.indexOf(area) + 1), id);

            try {
                GestorPausa.getInstancia().esperarSiPausado();
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }

            // Intenta atacar a un humano, si lo hay
            Humano objetivo = area.obtenerHumanoAleatorio();
            if (objetivo != null) {
                try {
                    atacar(objetivo);
                } catch (IOException ex) {
                    Logger.getLogger(Zombi.class.getName()).log(Level.SEVERE, null, ex);
                }
            } else {
                // No hay humanos disponibles en el área
                String msgSin = id + " no encuentra objetivo en " + area.getNombre() + ", espera";
                System.out.println(msgSin);
                try {
                    LoggerApocalipsis.getInstance().log(msgSin);
                } catch (IOException ex) {
                    Logger.getLogger(Zombi.class.getName()).log(Level.SEVERE, null, ex);
                }
            }

            try {
                long espera = 2000 + (long)(Math.random() * 1000);
                GestorPausa.getInstancia().dormirPausable(espera);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }

            // Salida del área insegura
            String msgSalir = id + " sale de " + area.getNombre();
            System.out.println(msgSalir);
            try {
                LoggerApocalipsis.getInstance().log(msgSalir);
            } catch (IOException ex) {
                Logger.getLogger(Zombi.class.getName()).log(Level.SEVERE, null, ex);
            }

            area.salirZombi(this);
            ultimaArea = area;
            ultimaAreaIdx = areaActualIdx;
        }
    }

    /**
     * Realiza el ataque a un humano: duración, defensa, o muerte y renacimiento.
     * 
     * @param h Humano objetivo.
     * @throws IOException Si falla el log.
     */
    private void atacar(Humano h) throws IOException {
        if (!h.intentarAtacar()) {
            String msg = id + " encuentra a " + h.getName() + " no disponible para atacar (muerto o siendo atacado)";
            System.out.println(msg);
            LoggerApocalipsis.getInstance().log(msg);
            return;
        }

        long duracion = 500 + (long)(Math.random() * 1000);
        String msgAtaca = id + " ataca a " + h.getName() + " en " + h.getArea().getNombre();
        System.out.println(msgAtaca);
        LoggerApocalipsis.getInstance().log(msgAtaca);

        try {
            Thread.sleep(duracion);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            h.finalizarAtaque();
            return;
        }

        // Determina si el humano se defiende con éxito (2/3 de probabilidad)
        boolean defensaOk = Math.random() < (2.0 / 3.0);
        if (defensaOk) {
            String msgDef = h.getName() + " se defiende con éxito de " + id;
            System.out.println(msgDef);
            LoggerApocalipsis.getInstance().log(msgDef);
            h.marcar();
            if (h.isMarcado()) h.volverAlRefugio();
        } else {
            String msgMuer = h.getName() + " muere atacado por " + id;
            System.out.println(msgMuer);
            LoggerApocalipsis.getInstance().log(msgMuer);
            contadorMuertes.incrementAndGet();
            h.morir();
            ControladorGUI.getInstance().eliminarHumanoDeInterfaz(h.getHumanId());
            areaRenacer(h);
        }

        h.finalizarAtaque();
    }

    /**
     * Registra el sistema compartido para permitir renacimiento de zombis.
     * 
     * @param sis Instancia de SistemaConcurrente.
     */
    public static void setSistema(SistemaConcurrente sis) {
        sistema = sis;
    }

    /**
     * Crea un nuevo zombi en el área insegura donde ha muerto un humano.
     * 
     * @param h Humano recién muerto.
     * @throws IOException Si falla el log.
     */
    private void areaRenacer(Humano h) throws IOException {
        String msgRenace = id + " renace un nuevo Zombi " + h.getName();
        System.out.println(msgRenace);
        LoggerApocalipsis.getInstance().log(msgRenace);

        Zombi nuevoZombi = new Zombi(Integer.parseInt(h.getName().substring(1)), areasInseguras);
        nuevoZombi.setPriority(getPriority());
        nuevoZombi.setAreaActual(h.getArea());

        if (sistema != null) sistema.registrarZombi(nuevoZombi);
        nuevoZombi.start();
    }

    /**
     * Devuelve el número total de muertes causadas por este zombi.
     * 
     * @return Número entero de muertes.
     */
    public int getMuertes() {
        return contadorMuertes.get();
    }

    /**
     * Devuelve el área insegura actual asociada al zombi (para renacimiento).
     * 
     * @return Área actual.
     */
    public AreaInsegura getAreaActual() {
        return areaActual;
    }

    /**
     * Asigna el área insegura actual (utilizado durante renacimiento).
     * 
     * @param areaActual Área a establecer.
     */
    public void setAreaActual(AreaInsegura areaActual) {
        this.areaActual = areaActual;
    }

    /**
     * Representación textual del zombi incluyendo sus muertes.
     * 
     * @return Cadena descriptiva.
     */
    @Override
    public String toString() {
        return id + " (muertes=" + contadorMuertes + ")";
    }
}