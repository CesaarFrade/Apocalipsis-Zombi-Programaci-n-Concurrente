package concurrente;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * Controlador de la interfaz gráfica. Singleton gestionando la actualización
 * de zonas (refugio, túneles, áreas inseguras) y la cantidad de comida.
 * Todas las operaciones en GUI se realizan en el hilo de eventos Swing.
 *
 * @author César
 */
public class ControladorGUI {
    // Instancia única del controlador (singleton)
    private static ControladorGUI instance;
    // Cerrojo para proteger cambios en estructuras internas antes de refrescar
    private final Lock lock = new ReentrantLock();
    // Contador de piezas de comida depositadas minus consumidas
    private int comida = 0;
    // Temporizador Swing para agrupar múltiples refrescos de GUI
    private javax.swing.Timer temporizadorRefresco;
    // Bandera indicando que hay refresco pendiente
    private boolean refrescoPendiente = false;
    // Campo de texto que muestra la cantidad total de comida
    private JTextField textoCantidadComida;

    // Paneles de texto para mostrar humanos en zonas del refugio
    private JTextArea areaZonaComun;
    private JTextArea areaDescanso;
    private JTextArea areaComedor;

    // Paneles de texto para túneles: desde refugio y desde zona insegura
    private JTextArea[] tunelesDesdeRefugio;
    private JTextArea[] tunelesDesdeZonaInsegura;
    // Campos de texto que muestran el id del humano/zombie cruzando actualmente
    private JTextField[] tuneles;

    // Paneles de texto para mostrar humanos y zombis en áreas inseguras
    private JTextArea[] zonasInsegurasHumanos;
    private JTextArea[] zonasInsegurasZombis;

    // Mapas de zona actual para cada id (humano o zombi)
    private final Map<String, String> humanZoneMap = new HashMap<>();
    private final Map<String, String> zombieZoneMap = new HashMap<>();

    /**
     * Constructor privado para singleton.
     */
    private ControladorGUI() {}

    /**
     * Obtiene la instancia única del controlador.
     */
    public static synchronized ControladorGUI getInstance() {
        if (instance == null) {
            instance = new ControladorGUI();
        }
        return instance;
    }

    /**
     * Registra los paneles y campos de la interfaz para su gestión.
     */
    public void registrarPaneles(
            JTextArea areaZonaComun,
            JTextArea areaDescanso,
            JTextArea areaComedor,
            JTextArea[] tunelesDesdeRefugio,
            JTextArea[] tunelesDesdeZonaInsegura,
            JTextField[] tuneles,
            JTextArea[] zonasInsegurasHumanos,
            JTextArea[] zonasInsegurasZombis,
            JTextField textoCantidadComida
    ) {
        this.areaZonaComun = areaZonaComun;
        this.areaDescanso = areaDescanso;
        this.areaComedor = areaComedor;
        this.tunelesDesdeRefugio = tunelesDesdeRefugio;
        this.tunelesDesdeZonaInsegura = tunelesDesdeZonaInsegura;
        this.tuneles = tuneles;
        this.zonasInsegurasHumanos = zonasInsegurasHumanos;
        this.zonasInsegurasZombis = zonasInsegurasZombis;
        this.textoCantidadComida = textoCantidadComida;
    }

    /**
     * Mueve un humano a la zona indicada.
     * Actualiza mapas internos y refresca GUI.
     */
    public void moverHumanoAZona(String zona, String id) {
        SwingUtilities.invokeLater(() -> {
            lock.lock();
            try {
                // Eliminar de zona anterior si existe
                String anterior = humanZoneMap.get(id);
                if (anterior != null) {
                    removeFromZone(anterior, id, false);
                }
                // Añadir a la nueva zona y actualizar mapa
                addToZone(zona, id, false);
                humanZoneMap.put(id, zona);
                refrescar();
            } finally {
                lock.unlock();
            }
        });
    }

    /**
     * Mueve un zombi a la zona indicada con lógica similar a humanos.
     */
    public void moverZombiAZona(String zona, String id) {
        SwingUtilities.invokeLater(() -> {
            lock.lock();
            try {
                String anterior = zombieZoneMap.get(id);
                if (anterior != null) {
                    removeFromZone(anterior, id, true);
                }
                addToZone(zona, id, true);
                zombieZoneMap.put(id, zona);
                refrescar();
            } finally {
                lock.unlock();
            }
        });
    }

    /**
     * Elimina un humano de la interfaz, usado cuando muere o renace.
     */
    public void eliminarHumanoDeInterfaz(String id) {
        SwingUtilities.invokeLater(() -> {
            lock.lock();
            try {
                String zona = humanZoneMap.remove(id);
                if (zona != null) {
                    removeFromZone(zona, id, false);
                    refrescar();
                }
            } finally {
                lock.unlock();
            }
        });
    }

    /**
     * Agrega un id (humano o zombi) al panel correspondiente según zona.
     */
    private void addToZone(String zona, String id, boolean isZombie) {
        String texto = id + ", ";
        switch (zona) {
            case "ZONA_COMUN":
                areaZonaComun.append(texto);
                break;
            case "ZONA_DESCANSO":
                areaDescanso.append(texto);
                break;
            case "ZONA_COMEDOR":
                areaComedor.append(texto);
                break;
            case "TUNEL_NORTE_ENTRADA":
                tunelesDesdeRefugio[0].append(texto);
                break;
            case "TUNEL_EST_ENTRADA":
                tunelesDesdeRefugio[1].append(texto);
                break;
            case "TUNEL_SUR_ENTRADA":
                tunelesDesdeRefugio[2].append(texto);
                break;
            case "TUNEL_OESTE_ENTRADA":
                tunelesDesdeRefugio[3].append(texto);
                break;
            case "TUNEL_NORTE_SALIDA":
                tunelesDesdeZonaInsegura[0].append(texto);
                tuneles[0].setText("");
                break;
            case "TUNEL_EST_SALIDA":
                tunelesDesdeZonaInsegura[1].append(texto);
                tuneles[1].setText("");
                break;
            case "TUNEL_SUR_SALIDA":
                tunelesDesdeZonaInsegura[2].append(texto);
                tuneles[2].setText("");
                break;
            case "TUNEL_OESTE_SALIDA":
                tunelesDesdeZonaInsegura[3].append(texto);
                tuneles[3].setText("");
                break;
            case "TUNEL_NORTE":
                tuneles[0].setText(id);
                break;
            case "TUNEL_EST":
                tuneles[1].setText(id);
                break;
            case "TUNEL_SUR":
                tuneles[2].setText(id);
                break;
            case "TUNEL_OESTE":
                tuneles[3].setText(id);
                break;
            case "AREA_INSEGURA_1":
                (isZombie ? zonasInsegurasZombis[0] : zonasInsegurasHumanos[0]).append(texto);
                break;
            case "AREA_INSEGURA_2":
                (isZombie ? zonasInsegurasZombis[1] : zonasInsegurasHumanos[1]).append(texto);
                break;
            case "AREA_INSEGURA_3":
                (isZombie ? zonasInsegurasZombis[2] : zonasInsegurasHumanos[2]).append(texto);
                break;
            case "AREA_INSEGURA_4":
                (isZombie ? zonasInsegurasZombis[3] : zonasInsegurasHumanos[3]).append(texto);
                break;
            default:
                System.out.println("Zona desconocida: " + zona);
        }
    }

    /**
     * Elimina un id de su panel anterior.
     */
    private void removeFromZone(String zona, String id, boolean isZombie) {
        String target = id + ", ";
        switch (zona) {
            case "ZONA_COMUN":
                areaZonaComun.setText(areaZonaComun.getText().replace(target, ""));
                break;
            case "ZONA_DESCANSO":
                areaDescanso.setText(areaDescanso.getText().replace(target, ""));
                break;
            case "ZONA_COMEDOR":
                areaComedor.setText(areaComedor.getText().replace(target, ""));
                break;
            case "TUNEL_NORTE_ENTRADA":
                tunelesDesdeRefugio[0].setText(tunelesDesdeRefugio[0].getText().replace(target, ""));
                break;
            case "TUNEL_EST_ENTRADA":
                tunelesDesdeRefugio[1].setText(tunelesDesdeRefugio[1].getText().replace(target, ""));
                break;
            case "TUNEL_SUR_ENTRADA":
                tunelesDesdeRefugio[2].setText(tunelesDesdeRefugio[2].getText().replace(target, ""));
                break;
            case "TUNEL_OESTE_ENTRADA":
                tunelesDesdeRefugio[3].setText(tunelesDesdeRefugio[3].getText().replace(target, ""));
                break;
            case "TUNEL_NORTE_SALIDA":
                tunelesDesdeZonaInsegura[0].setText(tunelesDesdeZonaInsegura[0].getText().replace(target, ""));
                break;
            case "TUNEL_EST_SALIDA":
                tunelesDesdeZonaInsegura[1].setText(tunelesDesdeZonaInsegura[1].getText().replace(target, ""));
                break;
            case "TUNEL_SUR_SALIDA":
                tunelesDesdeZonaInsegura[2].setText(tunelesDesdeZonaInsegura[2].getText().replace(target, ""));
                break;
            case "TUNEL_OESTE_SALIDA":
                tunelesDesdeZonaInsegura[3].setText(tunelesDesdeZonaInsegura[3].getText().replace(target, ""));
                break;
            case "TUNEL_NORTE": case "TUNEL_EST": case "TUNEL_SUR": case "TUNEL_OESTE":
                // Limpia id de cualquier campo de túnel donde esté
                for (int i = 0; i < tuneles.length; i++) {
                    if (tuneles[i].getText().equals(id)) {
                        tuneles[i].setText("");
                    }
                }
                break;
            case "AREA_INSEGURA_1": {
                JTextArea a1 = isZombie ? zonasInsegurasZombis[0] : zonasInsegurasHumanos[0];
                a1.setText(a1.getText().replace(target, ""));
                break;
            }
            case "AREA_INSEGURA_2": {
                JTextArea a2 = isZombie ? zonasInsegurasZombis[1] : zonasInsegurasHumanos[1];
                a2.setText(a2.getText().replace(target, ""));
                break;
            }
            case "AREA_INSEGURA_3": {
                JTextArea a3 = isZombie ? zonasInsegurasZombis[2] : zonasInsegurasHumanos[2];
                a3.setText(a3.getText().replace(target, ""));
                break;
            }
            case "AREA_INSEGURA_4": {
                JTextArea a4 = isZombie ? zonasInsegurasZombis[3] : zonasInsegurasHumanos[3];
                a4.setText(a4.getText().replace(target, ""));
                break;
            }
            default:
                // Zona desconocida, no hace nada
        }
    }

    /**
     * Agenda un refresco de la GUI tras 200ms, agrupando múltiples llamadas.
     */
    private void refrescar() {
        if (temporizadorRefresco == null) {
            temporizadorRefresco = new javax.swing.Timer(200, e -> {
                lock.lock();
                try {
                    if (refrescoPendiente) {
                        // Forzar re-pintado de todos los componentes
                        for (JTextArea a : tunelesDesdeRefugio) { a.revalidate(); a.repaint(); }
                        for (JTextArea a : tunelesDesdeZonaInsegura) { a.revalidate(); a.repaint(); }
                        for (JTextArea a : zonasInsegurasHumanos) { a.revalidate(); a.repaint(); }
                        for (JTextArea a : zonasInsegurasZombis) { a.revalidate(); a.repaint(); }
                        for (JTextField t : tuneles) { t.revalidate(); t.repaint(); }
                        refrescoPendiente = false;
                    }
                } finally {
                    lock.unlock();
                }
            });
            temporizadorRefresco.start();
        }
        refrescoPendiente = true;
    }

        public void incrementarComida(int comida) {
        lock.lock(); // Usar el lock de la clase
        try {
            this.comida += comida;
            textoCantidadComida.setText(String.valueOf(this.comida));
        } finally {
            lock.unlock();
        }
    }

    public void decrementarComida() {
        lock.lock(); // Usar el lock de la clase
        try {
            // Verificar que haya comida antes de decrementar
            if (this.comida > 0) {
                this.comida -= 1;
                textoCantidadComida.setText(String.valueOf(this.comida));
            } else {
                System.out.println("Error: Intento de decrementar comida cuando ya es 0");
            }
        } finally {
            lock.unlock();
        }
    }
}
