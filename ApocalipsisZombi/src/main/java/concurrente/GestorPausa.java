package concurrente;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

public class GestorPausa {
    private static final GestorPausa INSTANCIA = new GestorPausa();
    
    // Usamos AtomicBoolean para garantizar visibilidad entre hilos
    private final AtomicBoolean pausado = new AtomicBoolean(false);
    
    // CountDownLatch que se reinicia cada vez que cambiamos el estado
    private volatile CountDownLatch pausaLatch = new CountDownLatch(0);
    
    private GestorPausa() {}
    
    public static GestorPausa getInstancia() {
        return INSTANCIA;
    }
    
    /**
     * Cambia el estado de pausa.
     * @param pausar true para pausar, false para reanudar
     */
    public synchronized void setPausado(boolean pausar) {
        // Solo hacemos algo si el estado cambia
        if (pausado.get() != pausar) {
            pausado.set(pausar);
            
            if (pausar) {
                // Si estamos pausando, creamos un nuevo latch
                pausaLatch = new CountDownLatch(1);
                System.out.println("SISTEMA PAUSADO");
            } else {
                // Si estamos reanudando, liberamos el latch actual
                pausaLatch.countDown();
                System.out.println("SISTEMA REANUDADO");
            }
        }
    }
    
    /**
     * Verifica si el sistema está pausado
     */
    public boolean estaPausado() {
        return pausado.get();
    }
    
    /**
     * Bloquea el hilo actual si el sistema está pausado
     * hasta que se reanude.
     */
    public void esperarSiPausado() throws InterruptedException {
        CountDownLatch latchActual = pausaLatch;
        if (pausado.get() && latchActual.getCount() > 0) {
            System.out.println(Thread.currentThread().getName() + " esperando por pausa");
            latchActual.await();
            System.out.println(Thread.currentThread().getName() + " continúa después de pausa");
        }
    }
    
    /**
     * Duerme un total de `millis` ms pero
     * se detiene si el sistema está pausado.
     */
    public void dormirPausable(long millis) throws InterruptedException {
        long tiempoFinal = System.currentTimeMillis() + millis;
        
        while (System.currentTimeMillis() < tiempoFinal) {
            // Verificar pausa
            esperarSiPausado();
            
            // Calcular tiempo restante
            long restante = tiempoFinal - System.currentTimeMillis();
            if (restante <= 0) break;
            
            // Dormir en pequeños intervalos para responder rápido a la pausa
            Thread.sleep(Math.min(50, restante));
            
            // Volver a verificar pausa después de dormir
            if (pausado.get()) {
                esperarSiPausado();
                // Recalcular el tiempo final después de una pausa
                tiempoFinal = System.currentTimeMillis() + restante;
            }
        }
    }
}
