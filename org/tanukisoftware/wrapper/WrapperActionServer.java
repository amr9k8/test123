package org.tanukisoftware.wrapper;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.UnsupportedEncodingException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Hashtable;

public class WrapperActionServer implements Runnable {
   public static final byte COMMAND_SHUTDOWN = 83;
   public static final byte COMMAND_HALT_EXPECTED = 72;
   public static final byte COMMAND_RESTART = 82;
   public static final byte COMMAND_DUMP = 68;
   public static final byte COMMAND_HALT_UNEXPECTED = 85;
   public static final byte COMMAND_ACCESS_VIOLATION = 86;
   public static final byte COMMAND_APPEAR_HUNG = 71;
   private InetAddress m_bindAddr;
   private int m_port;
   private Thread m_runner;
   private boolean m_runnerStop = false;
   private ServerSocket m_serverSocket;
   private Hashtable m_actions = new Hashtable();
   private static WrapperPrintStream m_out;

   public WrapperActionServer(int port, InetAddress bindAddress) {
      this.m_port = port;
      this.m_bindAddr = bindAddress;
      boolean streamSet = false;
      if ("true".equals(System.getProperty("wrapper.use_sun_encoding"))) {
         String sunStdoutEncoding = System.getProperty("sun.stdout.encoding");
         if (sunStdoutEncoding != null && !sunStdoutEncoding.equals(System.getProperty("file.encoding"))) {
            try {
               m_out = new WrapperPrintStream(System.out, false, sunStdoutEncoding, "WrapperActionServer: ");
               streamSet = true;
            } catch (UnsupportedEncodingException var6) {
               System.out
                  .println(
                     WrapperManager.getRes()
                        .getString(
                           "Failed to set the encoding ''{0}'' when creating a WrapperPrintStream.\n Make sure the value of sun.stdout.encoding is correct.",
                           sunStdoutEncoding
                        )
                  );
            }
         }
      }

      if (!streamSet) {
         m_out = new WrapperPrintStream(System.out, "WrapperActionServer: ");
      }
   }

   public WrapperActionServer(int port) {
      this(port, null);
   }

   public void run() {
      if (Thread.currentThread() != this.m_runner) {
         throw new IllegalStateException(WrapperManager.getRes().getString("Private method."));
      } else {
         try {
            while (!this.m_runnerStop) {
               try {
                  Socket socket = this.m_serverSocket.accept();

                  int command;
                  try {
                     socket.setSoTimeout(15000);
                     command = socket.getInputStream().read();
                  } finally {
                     socket.close();
                  }

                  if (command >= 0) {
                     Runnable action;
                     synchronized (this.m_actions) {
                        action = (Runnable)this.m_actions.get(new Integer(command));
                     }

                     if (action != null) {
                        try {
                           action.run();
                        } catch (Throwable var27) {
                           m_out.println(WrapperManager.getRes().getString("Error processing action."));
                           var27.printStackTrace(m_out);
                        }
                     }
                  }
               } catch (Throwable var30) {
                  if (!this.m_runnerStop
                     || !(var30 instanceof InterruptedException)
                        && !(var30 instanceof SocketException)
                        && !(var30 instanceof InterruptedIOException)
                        && (!(var30 instanceof IOException) || var30.getMessage() == null || var30.getMessage().indexOf("Bad file descriptor") < 0)) {
                     m_out.println(WrapperManager.getRes().getString("Unexpected error."));
                     var30.printStackTrace(m_out);

                     try {
                        Thread.sleep(5000L);
                     } catch (InterruptedException var26) {
                     }
                  }
               }
            }
         } finally {
            synchronized (this) {
               this.m_runner = null;
               this.notify();
            }
         }
      }
   }

   public void start() throws IOException {
      this.m_serverSocket = new ServerSocket(this.m_port, 5, this.m_bindAddr);
      this.m_runner = new Thread(this, "WrapperActionServer_runner");
      this.m_runner.setDaemon(true);
      this.m_runner.start();
   }

   public void stop() throws Exception {
      Thread runner = this.m_runner;
      this.m_runnerStop = true;
      runner.interrupt();
      ServerSocket serverSocket = this.m_serverSocket;
      if (serverSocket != null) {
         try {
            serverSocket.close();
         } catch (IOException var7) {
         }
      }

      synchronized (this) {
         while (this.m_runner != null) {
            try {
               this.wait();
            } catch (InterruptedException var6) {
            }
         }
      }
   }

   public void registerAction(byte command, Runnable action) {
      synchronized (this.m_actions) {
         this.m_actions.put(new Integer(command), action);
      }
   }

   public void unregisterAction(byte command) {
      synchronized (this.m_actions) {
         this.m_actions.remove(new Integer(command));
      }
   }

   public void enableShutdownAction(boolean enable) {
      if (enable) {
         this.registerAction((byte)83, new WrapperActionServer$1(this));
      } else {
         this.unregisterAction((byte)83);
      }
   }

   public void enableHaltExpectedAction(boolean enable) {
      if (enable) {
         this.registerAction((byte)72, new WrapperActionServer$2(this));
      } else {
         this.unregisterAction((byte)72);
      }
   }

   public void enableRestartAction(boolean enable) {
      if (enable) {
         this.registerAction((byte)82, new WrapperActionServer$3(this));
      } else {
         this.unregisterAction((byte)82);
      }
   }

   public void enableThreadDumpAction(boolean enable) {
      if (enable) {
         this.registerAction((byte)68, new WrapperActionServer$4(this));
      } else {
         this.unregisterAction((byte)68);
      }
   }

   public void enableHaltUnexpectedAction(boolean enable) {
      if (enable) {
         this.registerAction((byte)85, new WrapperActionServer$5(this));
      } else {
         this.unregisterAction((byte)85);
      }
   }

   public void enableAccessViolationAction(boolean enable) {
      if (enable) {
         this.registerAction((byte)86, new WrapperActionServer$6(this));
      } else {
         this.unregisterAction((byte)86);
      }
   }

   public void enableAppearHungAction(boolean enable) {
      if (enable) {
         this.registerAction((byte)71, new WrapperActionServer$7(this));
      } else {
         this.unregisterAction((byte)71);
      }
   }
}
