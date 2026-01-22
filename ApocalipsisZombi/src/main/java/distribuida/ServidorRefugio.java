/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package distribuida;

import concurrente.Zombi;
import java.rmi.Naming;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;
import java.util.Map;

/**
 *
 * @author César
 */
public class ServidorRefugio extends UnicastRemoteObject implements EstadoRefugio {
    private final SistemaConcurrente sistema;

    /**
     * Constructor: recibe la instancia del sistema concurrente.
     */
    public ServidorRefugio(SistemaConcurrente sistema) throws RemoteException {
        super();
        this.sistema = sistema;
    }

    @Override
    public synchronized int getHumanosEnRefugio() throws RemoteException {
        return sistema.getHumanosEnRefugio();
    }

    @Override
    public synchronized Map<Integer, Integer> getHumanosEnTuneles() throws RemoteException {
        return sistema.getConteoHumanosPorTunel();
    }

    @Override
    public synchronized Map<Integer, Integer> getHumanosEnAreasInseguras() throws RemoteException {
        return sistema.getConteoHumanosPorAreaInsegura();
    }

    @Override
    public synchronized Map<Integer, Integer> getZombisEnAreasInseguras() throws RemoteException {
        return sistema.getConteoZombisPorAreaInsegura();
    }

    @Override
    public synchronized List<ZombiInfo> getRankingZombis() throws RemoteException {
        return sistema.getTopZombisLetales(3);
    }

    @Override
    public synchronized void pausar() throws RemoteException {
        sistema.pausarSimulacion();
    }

    @Override
    public synchronized void reanudar() throws RemoteException {
        sistema.reanudarSimulacion();
    }

    /**
     * Arranca el servidor RMI junto con la simulación concurrente.
     */
    public static void main(String[] args) {
        try {
            // Inicializar y arrancar la simulación concurrente
            SistemaConcurrente sistema = new SistemaConcurrente();
            sistema.start();
            
            // Establecer la referencia al sistema en la clase Zombi
            Zombi.setSistema(sistema);

            // Configurar RMI
            System.setProperty("java.rmi.server.hostname", "localhost");
            LocateRegistry.createRegistry(1099);
            ServidorRefugio impl = new ServidorRefugio(sistema);
            Naming.rebind("rmi://localhost/Refugio", impl);
            System.out.println("Servidor RMI listo en rmi://localhost/Refugio");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
