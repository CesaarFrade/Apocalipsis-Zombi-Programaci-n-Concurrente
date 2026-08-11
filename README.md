# Apocalipsis Zombi: Programación Concurrente y Distribuida

Simulación en Java de un apocalipsis zombi que pone en práctica conceptos de **programación concurrente y distribuida**. Miles de humanos (hilos) y zombis interactúan en un refugio con túneles, áreas inseguras, barreras de sincronización y un comedor compartido, mientras una GUI en Swing muestra el estado del sistema en tiempo real.

## Descripción del proyecto

El sistema modela un refugio al que llegan humanos de forma escalonada. Cada humano vive un ciclo de vida en su propio hilo:

1. Espera en la **zona común**.
2. Elige un túnel al azar y se agrupa con otros 2 humanos mediante una `CyclicBarrier` (grupos de 3).
3. Cruza el túnel hacia un **área insegura** para recolectar comida.
4. En el exterior puede ser atacado por zombis; si muere, **nace un nuevo zombi** en su lugar.
5. Regresa al refugio, deposita la comida en el **comedor**, descansa y vuelve a empezar.

Un **paciente cero** (zombi Z0000) inicia la propagación. La simulación admite **pausar y reanudar** globalmente, y puede monitorizarse de forma remota mediante **RMI**.

## Conceptos de programación concurrente

| Mecanismo | Uso |
|---|---|
| `Thread` | Cada humano y zombi es un hilo independiente |
| `CyclicBarrier` | Sincroniza grupos de 3 humanos por túnel |
| `Semaphore` (FIFO) | Controla el acceso ordenado a la barrera de cada túnel |
| `ReentrantLock` + `Condition` | Exclusión mutua en túneles y comedor |
| `CopyOnWriteArrayList` / `Collections.synchronizedList` | Colecciones thread-safe para entidades |
| `AtomicInteger` / `AtomicBoolean` | Contadores y banderas sin condiciones de carrera |
| `CountDownLatch` | Mecanismo de pausa/reanudación global |
| `ScheduledExecutorService` | Creación escalonada de humanos |
| `synchronized` / `volatile` | Control de visibilidad y secciones críticas |
| RMI (`Remote` / `UnicastRemoteObject`) | Monitorización y control remotos de la simulación |

## Arquitectura

```
src/main/java
├── concurrente/              # Simulación local (Swing + hilos)
│   ├── ApocalipsisZombi.java # Punto de entrada principal
│   ├── Humano.java           # Ciclo de vida del humano (Thread)
│   ├── Zombi.java            # Comportamiento del zombi (Thread)
│   ├── Tunel.java            # Recurso compartido con prioridad FIFO
│   ├── AreaInsegura.java     # Zonas donde humanos y zombis interactúan
│   ├── Comedor.java          # Almacén compartido de comida
│   ├── GestorPausa.java      # Pausa/reanudación global de hilos
│   ├── LoggerApocalipsis.java# Log singleton (apocalipsis.txt)
│   ├── ControladorGUI.java   # Singleton que refresca la GUI (EDT)
│   └── VentanaPrincipal.java # Ventana de la simulación local
└── distribuida/              # Parte distribuida (RMI)
    ├── SistemaConcurrente.java # Facade de arranque, control y consultas
    ├── ServidorRefugio.java    # Servidor RMI que publica EstadoRefugio
    ├── EstadoRefugio.java      # Interfaz remota
    ├── ZombiInfo.java          # DTO serializable (id, muertes)
    └── VentanaParte2.java      # Cliente remoto con estadísticas
```

## Requisitos

- Java **21** o superior
- Maven 3.x
- IDE recomendado: NetBeans (el proyecto se generó con NetBeans e incluye `nbactions.xml`)

## Compilar y ejecutar

Compilar:

```bash
mvn clean package
```

Ejecutar la simulación local (GUI + hilos):

```bash
mvn exec:java -Dexec.mainClass=concurrente.ApocalipsisZombi
```

O con el JAR generado:

```bash
java -jar target/ApocalipsisZombi-1.0-SNAPSHOT.jar
```

### Modo distribuido (RMI)

Para ver las estadísticas en la ventana remota:

1. Arranca el **servidor** (inicia la simulación y publica el objeto remoto en el puerto 1099):
   ```bash
   mvn exec:java -Dexec.mainClass=distribuida.ServidorRefugio
   ```
2. El servidor abre automáticamente `VentanaParte2`, el cliente remoto que consulta al servidor RMI cada segundo: humanos en refugio, por túnel, por área insegura, zombis por área y el **top 3 de zombis más letales**.

## Configuración

- `TOTAL_HUMANOS` define cuántos humanos se generan (por defecto `10000`).
- Los humanos se crean cada 0,5 a 2 segundos.
- El log de eventos se escribe en `C:\LogsProgramacion\apocalipsis.txt` (o en `apocalipsis.txt` en la raíz del proyecto, según la clase utilizada).

## Estructura de zonas (GUI)

- `ZONA_COMUN`, `ZONA_DESCANSO`, `ZONA_COMEDOR`: zonas del refugio.
- `TUNEL_NORTE/EST/SUR/OESTE`: túneles con entrada desde el refugio y salida desde las áreas inseguras.
- `AREA_INSEGURA_1..4`: zonas exteriores donde hay humanos recolectando y zombis atacando.
- Campo de **cantidad de comida**: contador de raciones depositadas y consumidas.

## Autores

Proyecto académico desarrollado en parejas
