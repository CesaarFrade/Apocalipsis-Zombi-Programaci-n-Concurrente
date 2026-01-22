/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package distribuida;

import java.io.Serializable;

/**
 *
 * @author César
 */
public class ZombiInfo implements Serializable {
    private String id;
    private int muertes;
    // constructor
    public ZombiInfo(String id, int muertes){
        this.id = id;
        this.muertes = muertes;
    }
    // getters y setters
    public String getId(){
        return id;
    }
    public void setMuertes(int muertes){
        this.muertes = muertes;
    }
    public int getMuertes(){
        return muertes;
    }
}
