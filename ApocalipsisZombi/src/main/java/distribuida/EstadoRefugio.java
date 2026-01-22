/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package distribuida;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;
import java.util.Map;

/**
 *
 * @author César
 */
public interface EstadoRefugio extends Remote{
    // Número de humanos dentro del refugio
    int getHumanosEnRefugio() throws RemoteException;
    
    // Número de humanos en cada túnel (clave: id túnel, valor: count)
    Map<Integer,Integer> getHumanosEnTuneles() throws RemoteException;
    
    // Número de humanos en cada área insegura (clave: id área, valor: count)
    Map<Integer,Integer> getHumanosEnAreasInseguras() throws RemoteException;
    
    // Número de zombis en cada área insegura
    Map<Integer,Integer> getZombisEnAreasInseguras() throws RemoteException;
    
    // Top 3 zombis más letales: lista de pares (ID_zombi, muertes)
    List<ZombiInfo> getRankingZombis() throws RemoteException;
    
    // Control remoto de ejecución
    void pausar() throws RemoteException;
    void reanudar() throws RemoteException;
}
