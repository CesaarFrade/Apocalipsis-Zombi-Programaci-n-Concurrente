/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package concurrente;

import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Representa el comedor del refugio, donde los humanos consumen las raciones de comida.
 * Gestiona de forma concurrente el depósito y toma de comida evitando condiciones de carrera.
 *
 * @author César
 */
public class Comedor {
    // Cerrojo para proteger el contador de comida y las condiciones asociadas
    private final Lock lock = new ReentrantLock();
    // Condición que indica si hay comida disponible para tomar
    private final Condition hayComida = lock.newCondition();
    // Cantidad actual de piezas de comida disponibles en el comedor
    private int comida = 0;

    /**
     * Libera un número de piezas disponibles en el comedor.
     * Despierta a todos los hilos que estén esperando tomar comida.
     *
     * @param comida número de piezas a agregar
     * @throws InterruptedException si el hilo es interrumpido mientras espera
     */
    public void depositar(int comida) throws InterruptedException {
        lock.lock();
        try {
            this.comida += comida;  // Incrementa el contador de raciones
            hayComida.signalAll();   // Señaliza a consumidores en espera
        } finally {
            lock.unlock();  // Libera el cerrojo siempre
        }
    }

    /**
     * Toma una pieza de comida del comedor.
     * Se bloquea hasta que haya al menos una pieza disponible.
     *
     * @throws InterruptedException si el hilo es interrumpido mientras espera
     */
    public void tomar() throws InterruptedException {
        lock.lock();
        try {
            // Espera activa por disponibilidad de comida
            while (comida <= 0) {
                hayComida.await();
            }
            comida -= 1;  // Consume una ración
        } finally {
            lock.unlock();  // Libera el cerrojo
        }
    }
}
