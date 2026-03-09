package org.tanukisoftware.wrapper;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.BindException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.security.AccessControlException;
import java.security.AccessController;
import java.security.AllPermission;
import java.security.CodeSource;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.StringTokenizer;
import org.tanukisoftware.wrapper.event.WrapperControlEvent;
import org.tanukisoftware.wrapper.event.WrapperEvent;
import org.tanukisoftware.wrapper.event.WrapperEventListener;
import org.tanukisoftware.wrapper.event.WrapperLogFileChangedEvent;
import org.tanukisoftware.wrapper.event.WrapperPingEvent;
import org.tanukisoftware.wrapper.event.WrapperSecondInvocationEvent;
import org.tanukisoftware.wrapper.event.WrapperServiceActionEvent;
import org.tanukisoftware.wrapper.event.WrapperServiceControlEvent;
import org.tanukisoftware.wrapper.event.WrapperServicePauseEvent;
import org.tanukisoftware.wrapper.event.WrapperServiceResumeEvent;
import org.tanukisoftware.wrapper.event.WrapperTickEvent;
import org.tanukisoftware.wrapper.jmx.WrapperManagerTesting;
import org.tanukisoftware.wrapper.security.WrapperEventPermission;
import org.tanukisoftware.wrapper.security.WrapperPermission;
import org.tanukisoftware.wrapper.security.WrapperServicePermission;
import org.tanukisoftware.wrapper.security.WrapperUserEventPermission;

public final class WrapperManager implements Runnable {
   private static final String WRAPPER_CONNECTION_THREAD_NAME = "Wrapper-Connection";
   private static final int DEFAULT_PORT = 15003;
   private static final int DEFAULT_CPU_TIMEOUT = 10000;
   private static final int TICK_MS = 100;
   private static final int TIMER_FAST_THRESHOLD = 1728000;
   private static final int TIMER_SLOW_THRESHOLD = 1728000;
   private static final int BACKEND_TYPE_UNKNOWN = 0;
   private static final int BACKEND_TYPE_SOCKET_V4 = 1;
   private static final int BACKEND_TYPE_SOCKET_V6 = 2;
   private static final int BACKEND_TYPE_PIPE = 4;
   private static final byte WRAPPER_MSG_START = 100;
   private static final byte WRAPPER_MSG_STOP = 101;
   private static final byte WRAPPER_MSG_RESTART = 102;
   private static final byte WRAPPER_MSG_PING = 103;
   private static final byte WRAPPER_MSG_STOP_PENDING = 104;
   private static final byte WRAPPER_MSG_START_PENDING = 105;
   private static final byte WRAPPER_MSG_STARTED = 106;
   private static final byte WRAPPER_MSG_STOPPED = 107;
   private static final byte WRAPPER_MSG_JAVA_PID = 108;
   private static final byte WRAPPER_MSG_KEY = 110;
   private static final byte WRAPPER_MSG_BADKEY = 111;
   private static final byte WRAPPER_MSG_LOW_LOG_LEVEL = 112;
   private static final byte WRAPPER_MSG_PING_TIMEOUT = 113;
   private static final byte WRAPPER_MSG_SERVICE_CONTROL_CODE = 114;
   private static final byte WRAPPER_MSG_PROPERTIES = 115;
   private static final byte WRAPPER_MSG_LOG = 116;
   private static final byte WRAPPER_MSG_CHILD_LAUNCH = -124;
   private static final byte WRAPPER_MSG_CHILD_TERM = -123;
   private static final byte WRAPPER_MSG_LOGFILE = -122;
   private static final byte WRAPPER_MSG_CHECK_DEADLOCK = -121;
   private static final byte WRAPPER_MSG_DEADLOCK = -120;
   private static final byte WRAPPER_MSG_APPEAR_ORPHAN = -119;
   private static final byte WRAPPER_MSG_PAUSE = -118;
   private static final byte WRAPPER_MSG_RESUME = -117;
   private static final byte WRAPPER_MSG_GC = -116;
   private static final byte WRAPPER_MSG_FIRE_USER_EVENT = -115;
   private static final byte WRAPPER_MSG_SECOND_INVOCATION_EVENT = -114;
   private static final byte WRAPPER_MSG_FIRE_CTRL_EVENT = -113;
   private static final byte WRAPPER_MSG_SUSPEND_TIMEOUTS = -112;
   private static final byte WRAPPER_MSG_RESUME_TIMEOUTS = -111;
   public static final int WRAPPER_CTRL_C_EVENT = 200;
   public static final int WRAPPER_CTRL_CLOSE_EVENT = 201;
   public static final int WRAPPER_CTRL_LOGOFF_EVENT = 202;
   public static final int WRAPPER_CTRL_SHUTDOWN_EVENT = 203;
   public static final int WRAPPER_CTRL_TERM_EVENT = 204;
   public static final int WRAPPER_CTRL_HUP_EVENT = 205;
   public static final int WRAPPER_CTRL_USR1_EVENT = 206;
   public static final int WRAPPER_CTRL_USR2_EVENT = 207;
   public static final int WRAPPER_LOG_LEVEL_DEBUG = 1;
   public static final int WRAPPER_LOG_LEVEL_INFO = 2;
   public static final int WRAPPER_LOG_LEVEL_STATUS = 3;
   public static final int WRAPPER_LOG_LEVEL_WARN = 4;
   public static final int WRAPPER_LOG_LEVEL_ERROR = 5;
   public static final int WRAPPER_LOG_LEVEL_FATAL = 6;
   public static final int WRAPPER_LOG_LEVEL_ADVICE = 7;
   public static final int WRAPPER_LOG_LEVEL_NOTICE = 8;
   public static final int SERVICE_CONTROL_CODE_START = 65536;
   public static final int SERVICE_CONTROL_CODE_STOP = 1;
   public static final int SERVICE_CONTROL_CODE_PAUSE = 2;
   public static final int SERVICE_CONTROL_CODE_CONTINUE = 3;
   public static final int SERVICE_CONTROL_CODE_INTERROGATE = 4;
   public static final int SERVICE_CONTROL_CODE_SHUTDOWN = 5;
   public static final int SERVICE_CONTROL_CODE_POWEREVENT_QUERYSUSPEND = 3328;
   public static final int SERVICE_CONTROL_CODE_POWEREVENT_QUERYSUSPENDFAILED = 3330;
   public static final int SERVICE_CONTROL_CODE_POWEREVENT_SUSPEND = 3332;
   public static final int SERVICE_CONTROL_CODE_POWEREVENT_RESUMECRITICAL = 3334;
   public static final int SERVICE_CONTROL_CODE_POWEREVENT_RESUMESUSPEND = 3335;
   public static final int SERVICE_CONTROL_CODE_POWEREVENT_BATTERYLOW = 3337;
   public static final int SERVICE_CONTROL_CODE_POWEREVENT_POWERSTATUSCHANGE = 3338;
   public static final int SERVICE_CONTROL_CODE_POWEREVENT_OEMEVENT = 3339;
   public static final int SERVICE_CONTROL_CODE_POWEREVENT_RESUMEAUTOMATIC = 3346;
   private static PrintStream m_out;
   private static PrintStream m_err;
   private static WrapperPrintStream m_outInfo;
   private static WrapperPrintStream m_outError;
   private static WrapperPrintStream m_outDebug;
   private static String m_os;
   private static String m_arch;
   private static boolean m_windows = false;
   private static boolean m_macosx = false;
   private static boolean m_aix = false;
   private static boolean m_zos = false;
   private static boolean m_securityManagerChecked = false;
   private static boolean m_disposed = false;
   private static boolean m_starting = false;
   private static boolean m_started = false;
   private static WrapperManager m_instance = null;
   private static Thread m_hook = null;
   private static boolean m_hookTriggered = false;
   private static boolean m_hookRemoveFailed = false;
   private static boolean m_shutdownJVMComplete = false;
   private static Map m_shutdownLockMap = new HashMap();
   private static int m_shutdownLocks = 0;
   private static int m_runningExecs = 0;
   private static String[] m_args;
   private static int m_backendType = 0;
   private static boolean m_backendConnected = false;
   private static OutputStream m_backendOS = null;
   private static InputStream m_backendIS = null;
   private static int m_port = 15003;
   private static int m_jvmPort;
   private static int m_jvmPortMin;
   private static int m_jvmPortMax;
   private static String m_wrapperPortAddress = null;
   private static String m_key;
   private static int m_soTimeout = -1;
   private static long m_cpuTimeout = 10000L;
   private static int m_startedTicks;
   private static int m_lowLogLevel = 9;
   private static boolean m_ignoreSignals = false;
   private static boolean m_detachStarted = false;
   private static Thread m_commRunner;
   private static boolean m_commRunnerStarted = false;
   private static Thread m_eventRunner;
   private static int m_eventRunnerTicks;
   private static Thread m_startupRunner;
   private static boolean m_useSystemTime;
   private static int m_timerFastThreshold;
   private static int m_timerSlowThreshold;
   private static boolean m_disableTests;
   private static boolean m_listenerForceStop;
   private static int m_jvmBits;
   private static volatile int m_ticks;
   private static WrapperListener m_listener;
   private static int m_lastPingTicks;
   private static Socket m_backendSocket;
   private static boolean m_appearHung = false;
   private static int m_slowSeconds = 0;
   private static boolean m_ignoreUserLogoffs = false;
   private static boolean m_service = false;
   private static boolean m_debug = false;
   private static boolean m_logFinalizer = false;
   private static int m_jvmId = 0;
   private static boolean m_stoppingInit = false;
   private static boolean m_stopping = false;
   private static Thread m_stoppingThread;
   private static boolean m_stopped = false;
   private static String m_pendingStopMessage = null;
   private static int m_exitCode;
   private static boolean m_libraryOK = false;
   private static boolean m_libraryLoaded = false;
   private static boolean m_libraryVersionOk = false;
   private static boolean m_wrapperVersionOk = false;
   private static byte[] m_commandBuffer = new byte[512];
   private static File m_logFile = null;
   private static WrapperProperties m_properties;
   private static List m_wrapperEventListenerMaskList = new ArrayList();
   private static WrapperManager.WrapperEventListenerMask[] m_wrapperEventListenerMasks = null;
   private static boolean m_produceCoreEvents = false;
   private static WrapperResources m_res;
   private static boolean m_professionalEdition;
   private static boolean m_standardEdition;
   private static char PROPERTY_SEPARATOR = '\t';
   private static byte[] m_backendReadBuffer = new byte[256];

   public static WrapperResources getRes() {
      return m_res;
   }

   private static void logPackageInfo(Class clazz) {
      if (m_debug) {
         Package pkg = WrapperManager.class.getPackage();
         if (pkg == null) {
            m_outDebug.println(getRes().getString("{0} package not found.", clazz.getName()));
         } else {
            m_outDebug.println(getRes().getString("{0} package information:", clazz.getName()));
            m_outDebug.println(getRes().getString("  Implementation Title: {0}", pkg.getImplementationTitle()));
            m_outDebug.println(getRes().getString("  Implementation Vendor: {0}", pkg.getImplementationVendor()));
            m_outDebug.println(getRes().getString("  Implementation Version: {0}", pkg.getImplementationVersion()));
            m_outDebug.println(getRes().getString("  Is Sealed?: {0}", pkg.isSealed() ? getRes().getString("True") : getRes().getString("False")));
         }

         ProtectionDomain proDom = clazz.getProtectionDomain();
         m_outDebug.println(getRes().getString("{0} protection domain:", clazz.getName()));
         CodeSource codeSource = proDom.getCodeSource();
         URL jarLocation = codeSource.getLocation();
         m_outDebug.println(getRes().getString("  Location: {0}", jarLocation));

         try {
            InputStream is = jarLocation.openStream();

            try {
               int jarSize = 0;
               MessageDigest md = MessageDigest.getInstance("MD5");

               int data;
               while ((data = is.read()) >= 0) {
                  jarSize++;
                  md.update((byte)(data & 0xFF));
               }

               m_outDebug.println(getRes().getString("    Size: {0}", new Integer(jarSize)));
               byte[] bytes = md.digest();
               StringBuffer sb = new StringBuffer();

               for (int i = 0; i < bytes.length; i++) {
                  String val = Integer.toString(bytes[i] & 255, 16).toLowerCase();
                  if (val.length() == 1) {
                     sb.append("0");
                  }

                  sb.append(val);
               }

               m_outDebug.println(getRes().getString("    MD5: {0}", sb));
            } finally {
               is.close();
            }
         } catch (NoSuchAlgorithmException var18) {
            m_outDebug.println(getRes().getString("    Unable to calculate MD5: {0}", var18));
         } catch (IOException var19) {
            m_outDebug.println(getRes().getString("    Unable to access location: {0}", var19));
         }
      }
   }

   private static void privilegedClassInit() {
      m_out = System.out;
      m_err = System.err;
      boolean streamsSet = false;
      if ("true".equals(System.getProperty("wrapper.use_sun_encoding"))) {
         String sunStdoutEncoding = System.getProperty("sun.stdout.encoding");
         if (sunStdoutEncoding != null && !sunStdoutEncoding.equals(System.getProperty("file.encoding"))) {
            try {
               m_outInfo = new WrapperPrintStream(m_out, false, sunStdoutEncoding, "WrapperManager: ");
               m_outError = new WrapperPrintStream(m_out, false, sunStdoutEncoding, "WrapperManager Error: ");
               m_outDebug = new WrapperPrintStream(m_out, false, sunStdoutEncoding, "WrapperManager Debug: ");
               streamsSet = true;
            } catch (UnsupportedEncodingException var8) {
               System.out
                  .println(
                     "Failed to set the encoding '"
                        + sunStdoutEncoding
                        + "' when creating a WrapperPrintStream.\n Make sure the value of sun.stdout.encoding is correct."
                  );
            }
         }
      }

      if (!streamsSet) {
         m_outInfo = new WrapperPrintStream(m_out, "WrapperManager: ");
         m_outError = new WrapperPrintStream(m_out, "WrapperManager Error: ");
         m_outDebug = new WrapperPrintStream(m_out, "WrapperManager Debug: ");
      }

      m_properties = new WrapperProperties();
      m_properties.lock();
      m_res = new WrapperResources();
      checkSecurityManager();
      m_debug = WrapperSystemPropertyUtil.getBooleanProperty("wrapper.debug", false);
      if (m_debug) {
         m_outDebug.println(
            "WrapperManager class initialized by thread: "
               + Thread.currentThread().getName()
               + "   Using classloader: "
               + WrapperManager.class.getClassLoader().toString()
         );
      }

      m_outInfo.println("Initializing...");
      m_key = System.getProperty("wrapper.key");
      m_logFinalizer = WrapperSystemPropertyUtil.getBooleanProperty("wrapper.logFinalizers", false);
      m_jvmId = WrapperSystemPropertyUtil.getIntProperty("wrapper.jvmid", 1);
      if (m_debug) {
         m_outDebug.println("JVM #" + m_jvmId);
      }

      m_jvmBits = WrapperSystemPropertyUtil.getIntProperty("sun.arch.data.model", -1);
      if (m_jvmBits == -1) {
         m_jvmBits = WrapperSystemPropertyUtil.getIntProperty("com.ibm.vm.bitmode", -1);
      }

      if (m_debug) {
         if (m_jvmBits > 0) {
            m_outDebug.println("Running a " + m_jvmBits + "-bit JVM.");
         } else {
            m_outDebug.println("The bit depth of this JVM could not be determined.");
         }
      }

      logPackageInfo(WrapperManager.class);
      m_detachStarted = WrapperSystemPropertyUtil.getBooleanProperty("wrapper.detachStarted", false);
      m_ticks = 2147483447;
      m_useSystemTime = WrapperSystemPropertyUtil.getBooleanProperty("wrapper.use_system_time", false);
      m_timerFastThreshold = WrapperSystemPropertyUtil.getIntProperty("wrapper.timer_fast_threshold", 1728000) * 1000 / 100;
      m_timerSlowThreshold = WrapperSystemPropertyUtil.getIntProperty("wrapper.timer_slow_threshold", 1728000) * 1000 / 100;
      m_disableTests = WrapperSystemPropertyUtil.getBooleanProperty("wrapper.disable_tests", false);
      boolean disableShutdownHook = WrapperSystemPropertyUtil.getBooleanProperty("wrapper.disable_shutdown_hook", false);
      m_listenerForceStop = WrapperSystemPropertyUtil.getBooleanProperty("wrapper.listener.force_stop", false);
      m_soTimeout = WrapperSystemPropertyUtil.getIntProperty("wrapper.backend.so_timeout", -1) * 1000;
      if (!disableShutdownHook) {
         if (m_debug) {
            m_outDebug.println("Registering shutdown hook");
         }

         m_hook = new WrapperManager$2("Wrapper-Shutdown-Hook");
         Runtime.getRuntime().addShutdownHook(m_hook);
      }

      m_backendType = 0;
      m_port = 0;
      m_jvmPort = 0;
      m_jvmPortMin = 0;
      m_jvmPortMax = 0;
      if (m_key == null) {
         if (m_debug) {
            m_outDebug.println("Not using the Wrapper.  (key not specified)");
         }

         m_service = false;
         m_cpuTimeout = 31557600000L;
      } else {
         if (m_debug) {
            m_outDebug.println(getRes().getString("Using the Wrapper"));
         }

         if (WrapperSystemPropertyUtil.getBooleanProperty("wrapper.disable_console_input", false)) {
            System.setIn(new WrapperManager.WrapperInputStream(null));
         }

         String backendType = WrapperSystemPropertyUtil.getStringProperty("wrapper.backend", "SOCKET");
         if (backendType.equalsIgnoreCase("PIPE")) {
            m_backendType = 4;
         } else {
            if (backendType.equalsIgnoreCase("SOCKET")) {
               m_backendType = 1;
            } else {
               m_backendType = 2;
            }

            if ((m_wrapperPortAddress = System.getProperty("wrapper.port.address")) == null) {
               if (m_backendType == 1) {
                  m_wrapperPortAddress = "127.0.0.1";
               } else {
                  m_wrapperPortAddress = "::1";
               }
            }

            String sPort;
            if ((sPort = System.getProperty("wrapper.port")) == null) {
               String msg = "The 'wrapper.port' system property was not set.";
               m_outError.println(msg);
               throw new ExceptionInInitializerError(msg);
            }

            try {
               m_port = Integer.parseInt(sPort);
            } catch (NumberFormatException var7) {
               String msg = "'" + sPort + "' is not a valid value for 'wrapper.port'.";
               m_outError.println(msg);
               throw new ExceptionInInitializerError(msg);
            }

            m_jvmPort = WrapperSystemPropertyUtil.getIntProperty("wrapper.jvm.port", -1);
            m_jvmPortMin = WrapperSystemPropertyUtil.getIntProperty("wrapper.jvm.port.min", 31000);
            m_jvmPortMax = WrapperSystemPropertyUtil.getIntProperty("wrapper.jvm.port.max", 31999);
         }

         m_ignoreSignals = WrapperSystemPropertyUtil.getBooleanProperty("wrapper.ignore_signals", false);
         m_service = WrapperSystemPropertyUtil.getBooleanProperty("wrapper.service", false);
         String sCPUTimeout = System.getProperty("wrapper.cpu.timeout");
         if (sCPUTimeout == null) {
            m_cpuTimeout = 10000L;
         } else {
            try {
               m_cpuTimeout = Integer.parseInt(sCPUTimeout) * 1000L;
            } catch (NumberFormatException var6) {
               String msg = "'" + sCPUTimeout + "' is not a valid value for 'wrapper.cpu.timeout'.";
               m_outError.println(msg);
               throw new ExceptionInInitializerError(msg);
            }
         }
      }

      if (WrapperSystemPropertyUtil.getBooleanProperty(WrapperManager.class.getName() + ".mbean", true)) {
         registerMBean(new org.tanukisoftware.wrapper.jmx.WrapperManager(), "org.tanukisoftware.wrapper:type=WrapperManager");
      }

      if (WrapperSystemPropertyUtil.getBooleanProperty(WrapperManager.class.getName() + ".mbean.testing", false)) {
         registerMBean(new WrapperManagerTesting(), "org.tanukisoftware.wrapper:type=WrapperManagerTesting");
      }

      initializeNativeLibrary();
      if (isNativeLibraryOk()) {
         try {
            System.setProperty("wrapper.java.pid", Integer.toString(nativeGetJavaPID()));
         } catch (Throwable var9) {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Call to nativeGetJavaPID() failed: {0}", var9));
            }
         }
      }

      m_eventRunnerTicks = getTicks();
      m_eventRunner = new WrapperManager$3("Wrapper-Control-Event-Monitor");
      m_eventRunner.setDaemon(true);
      m_eventRunner.start();
      String fullVersion = System.getProperty("java.fullversion");
      String vendor = System.getProperty("java.vm.vendor", "");
      String os = System.getProperty("os.name", "").toLowerCase();
      if (fullVersion == null) {
         fullVersion = System.getProperty("java.runtime.version") + " " + System.getProperty("java.vm.name");
      }

      if (m_debug) {
         m_outDebug.println(getRes().getString("Java PID       : {0}", Integer.toString(getJavaPID())));
         m_outDebug.println(getRes().getString("Java Version   : {0}", fullVersion));
         m_outDebug.println(getRes().getString("Java VM Vendor : {0}", vendor));
         m_outDebug.println(getRes().getString("OS Name        : {0}", System.getProperty("os.name", "")));
         m_outDebug.println(getRes().getString("OS Arch        : {0}", System.getProperty("os.arch", "")));
         m_outDebug.println();
      }

      m_startupRunner = new WrapperManager$4("Wrapper-Startup-Runner");
      m_startupRunner.setDaemon(false);
      m_startupRunner.start();
      m_instance = new WrapperManager();
   }

   protected void finalize() throws Throwable {
      try {
         if (isLoggingFinalizers()) {
            System.out.println("WrapperManager.finalize");
         }
      } finally {
         super.finalize();
      }
   }

   private static native void nativeInit(boolean var0);

   private static native void nativeLoadWrapperProperties();

   private static native void nativeDispose(boolean var0);

   private static native String nativeGetLibraryVersion();

   private static native int nativeGetJavaPID();

   private static native boolean nativeIsProfessionalEdition();

   private static native boolean nativeIsStandardEdition();

   private static native int nativeGetControlEvent();

   private static native int nativeRedirectPipes();

   private static native void nativeRequestThreadDump();

   private static native void accessViolationInner();

   private static native void nativeRaiseExceptionInner(int var0);

   private static native void nativeRaiseFailFastExceptionInner();

   private static native void nativeSetConsoleTitle(String var0);

   private static native WrapperUser nativeGetUser(boolean var0);

   private static native WrapperUser nativeGetInteractiveUser(boolean var0);

   private static native WrapperWin32Service[] nativeListServices();

   private static native WrapperWin32Service nativeSendServiceControlCode(String var0, int var1);

   private static native WrapperProcess nativeExec(String[] var0, String var1, WrapperProcessConfig var2, boolean var3);

   private static native String nativeWrapperGetEnv(String var0) throws NullPointerException;

   private static native WrapperResources nativeLoadWrapperResources(String var0, String var1, boolean var2);

   private static native boolean nativeCheckDeadLocks();

   private static native int nativeGetPortStatus(int var0, String var1, int var2);

   public static native int nativeGetDpiScale();

   public static native int nativeGetDpiAwareness();

   public static native void nativeSetDpiAwareness(int var0);

   private static int getSystemTicks() {
      return (int)(System.currentTimeMillis() / 100L);
   }

   private static int getTicks() {
      return m_useSystemTime ? getSystemTicks() : m_ticks;
   }

   private static long getTickAge(int start, int end) {
      return (end - start) * 100L;
   }

   private static String loadNativeLibrary(String name, String file) {
      try {
         checkOldLibraryOnAix(file);
         System.loadLibrary(name);
         if (m_debug) {
            m_outDebug.println(getRes().getString("  Attempt to load native library with name: {0}  Result: {1}", file, getRes().getString("Success!")));
         }

         return null;
      } catch (UnsatisfiedLinkError var4) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("  Attempt to load native library with name: {0}  Result: {1}", file, var4.getMessage()));
         }

         String error = var4.getMessage();
         if (error == null) {
            error = var4.toString();
         }

         return error;
      } catch (Throwable var5) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("  Attempt to load native library with name: {0}  Result: {1}", file, var5.getMessage()));
         }

         return var5.toString();
      }
   }

   private static void registerMBean(Object mbean, String name) {
      Class classManagementFactory;
      Class classMBeanServer;
      Class classObjectName;
      try {
         classManagementFactory = Class.forName("java.lang.management.ManagementFactory");
         classMBeanServer = Class.forName("javax.management.MBeanServer");
         classObjectName = Class.forName("javax.management.ObjectName");
      } catch (ClassNotFoundException var10) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("Registering MBeans not supported by current JVM: {0}", name));
         }

         return;
      }

      try {
         Method methodGetPlatformMBeanServer = classManagementFactory.getMethod("getPlatformMBeanServer", (Class<?>[])null);
         Constructor constructorObjectName = classObjectName.getConstructor(String.class);
         Method methodRegisterMBean = classMBeanServer.getMethod("registerMBean", Object.class, classObjectName);
         Object mbs = methodGetPlatformMBeanServer.invoke((Object)null, (Object[])null);
         Object oName = constructorObjectName.newInstance(name);
         methodRegisterMBean.invoke(mbs, mbean, oName);
         if (m_debug) {
            m_outDebug.println(getRes().getString("Registered MBean with Platform MBean Server: {0}", name));
         }
      } catch (Throwable var11) {
         if (var11 instanceof ClassNotFoundException) {
            m_outError.println("Using MBean requires at least a JVM version 1.5.");
         }

         m_outError.println("Unable to register the " + name + " MBean.");
         var11.printStackTrace(m_outError);
      }
   }

   private static File locateFileOnPath(String file, String path) {
      String pathSep = System.getProperty("path.separator");
      StringTokenizer st = new StringTokenizer(path, pathSep);

      while (st.hasMoreTokens()) {
         File libFile = new File(new File(st.nextToken()), file);
         if (libFile.exists()) {
            return libFile;
         }
      }

      return null;
   }

   private static String generateDetailedNativeLibraryBaseName(String baseName, int jvmBits) {
      String os = System.getProperty("os.name", "").toLowerCase();
      if (os.startsWith("windows")) {
         os = "windows";
         m_windows = true;
      } else if (os.equals("sunos")) {
         os = "solaris";
      } else if (os.equals("hp-ux") || os.equals("hp-ux64")) {
         os = "hpux";
      } else if (os.equals("mac os x")) {
         os = "macosx";
         m_macosx = true;
      } else if (os.equals("unix_sv")) {
         os = "unixware";
      } else if (os.equals("os/400")) {
         os = "os400";
      } else if (os.equals("z/os")) {
         os = "zos";
         m_zos = true;
      } else if (os.indexOf("aix") > -1) {
         m_aix = true;
      }

      m_os = os;
      String arch = System.getProperty("os.arch", "").toLowerCase();
      if (m_macosx) {
         if (arch.startsWith("arm") || arch.startsWith("aarch")) {
            arch = "arm";
         } else if (arch.equals("ppc") || arch.equals("ppc64") || arch.equals("x86") || arch.equals("x86_64")) {
            arch = "universal";
         }
      } else if (arch.equals("amd64")
         || arch.equals("athlon")
         || arch.equals("x86_64")
         || arch.equals("i686")
         || arch.equals("i586")
         || arch.equals("i486")
         || arch.equals("i386")) {
         arch = "x86";
      } else if (arch.startsWith("ia32") || arch.startsWith("ia64")) {
         arch = "ia";
      } else if (arch.startsWith("sparc")) {
         arch = "sparc";
      } else if (arch.startsWith("ppc64le")) {
         arch = "ppcle";
      } else if (!arch.equals("power") && !arch.equals("powerpc") && !arch.equals("ppc64")) {
         if (arch.startsWith("pa_risc") || arch.startsWith("pa-risc")) {
            arch = "parisc";
         } else if (!arch.startsWith("arm") && !arch.startsWith("aarch")) {
            if (arch.equals("s390") || arch.equals("s390x")) {
               arch = "390";
            }
         } else if (jvmBits == 64) {
            arch = "arm";
         } else {
            arch = System.getProperty("wrapper.arch");
         }
      } else if (m_aix) {
         arch = "ppc";
      } else {
         arch = "ppcbe";
      }

      m_arch = arch;
      return baseName + "-" + os + "-" + arch + "-" + jvmBits;
   }

   public static String generateDetailedNativeBaseName(String baseName) {
      return generateDetailedNativeLibraryBaseName(baseName, m_jvmBits);
   }

   private static String mapSharedLibraryName(String name) {
      String result = System.mapLibraryName(name);
      if (isAIX() && result.endsWith(".a")) {
         result = result.substring(0, result.length() - 2).concat(".so");
      }

      return result;
   }

   private static void checkOldLibraryOnAix(String libName) {
      if (isAIX()) {
         if (libName.endsWith(".so")) {
            libName = libName.substring(0, libName.length() - 3).concat(".a");
         }

         String pathSep = System.getProperty("path.separator");
         String[] libPaths = System.getProperty("java.library.path").split(pathSep);

         for (int j = 0; j < libPaths.length; j++) {
            File libFile = locateFileOnPath(libName, libPaths[j]);
            if (libFile != null) {
               m_outInfo.println(getRes().getString("WARNING - {0} was found in {1}.", libName, libPaths[j]));
               m_outInfo.println(getRes().getString("          Recent Wrapper''s native libraries have a ''.so'' suffix."));
               m_outInfo.println(getRes().getString("          Depending on the version of Java that is used, {0}", libName));
               m_outInfo.println(getRes().getString("          may be loaded instead of a more recent library."));
               m_outInfo.println(getRes().getString("          Please remove {0} and make sure that the latest version", libName));
               m_outInfo.println(getRes().getString("          of the Wrapper''s native library is in the lib folder."));
            }
         }
      }
   }

   private static void initializeNativeLibrary() {
      String baseName = System.getProperty("wrapper.native_library");
      if (baseName == null) {
         m_outInfo.println("WARNING - The wrapper.native_library system property was not");
         m_outInfo.println("          set. Using the default value, 'wrapper'.");
         baseName = "wrapper";
      }

      String[] detailedNames = new String[4];
      if (m_jvmBits > 0) {
         detailedNames[0] = generateDetailedNativeLibraryBaseName(baseName, m_jvmBits);
      } else {
         detailedNames[0] = generateDetailedNativeLibraryBaseName(baseName, 32);
         detailedNames[1] = generateDetailedNativeLibraryBaseName(baseName, 64);
      }

      String file = mapSharedLibraryName(baseName);
      String[] detailedFiles = new String[detailedNames.length];

      for (int i = 0; i < detailedNames.length; i++) {
         if (detailedNames[i] != null) {
            detailedFiles[i] = mapSharedLibraryName(detailedNames[i]);
         }
      }

      String[] detailedErrors = new String[detailedNames.length];
      String baseError = null;
      if (m_debug) {
         m_outDebug.println(
            "Load native library.  There are multiple possible file names and the first to be found will be used.  Errors loading non-existing files is normal and is only a problem if they all fail."
         );
      }

      m_libraryOK = false;

      for (int ix = 0; ix < detailedNames.length; ix++) {
         if (detailedNames[ix] != null) {
            detailedErrors[ix] = loadNativeLibrary(detailedNames[ix], detailedFiles[ix]);
            if (detailedErrors[ix] == null) {
               m_libraryOK = true;
               break;
            }
         }
      }

      if (!m_libraryOK && (baseError = loadNativeLibrary(baseName, file)) == null) {
         m_libraryOK = true;
      }

      if (m_libraryOK) {
         m_libraryLoaded = true;
         if (m_debug) {
            m_outDebug.println("  Successfully loaded native library.");
         }

         try {
            m_professionalEdition = nativeIsProfessionalEdition();
         } catch (Throwable var13) {
            if (m_debug) {
               m_outDebug.println("Call to nativeIsProfessionalEdition() failed: " + var13);
            }

            m_professionalEdition = false;
         }

         try {
            m_standardEdition = nativeIsStandardEdition();
         } catch (Throwable var12) {
            if (m_debug) {
               m_outDebug.println("Call to nativeIsStandardEdition() failed: " + var12);
            }

            m_standardEdition = false;
         }

         m_res = loadWrapperResourcesInner(
            System.getProperty("wrapper.lang.domain") + "jni", WrapperSystemPropertyUtil.getStringProperty("wrapper.lang.folder", "../lang"), true
         );
         if (m_debug) {
            m_outDebug.println(getRes().getString("Loaded localized resources."));
         }

         if (m_debug) {
            m_outDebug.println(getRes().getString("Calling native initialization method."));
         }

         nativeInit(m_debug);
         if (m_stoppingInit) {
            m_libraryOK = false;
         }
      } else {
         m_libraryLoaded = false;
         String libPath = System.getProperty("java.library.path");
         m_outInfo.println();
         if (libPath.equals("")) {
            m_outInfo.println("ERROR - Unable to load the Wrapper's native library because the");
            m_outInfo.println("        java.library.path was set to ''.  Please see the");
            m_outInfo.println("        documentation for the wrapper.java.library.path");
            m_outInfo.println("        configuration property.");
         } else {
            String error = null;
            File libFile = null;

            for (int ixx = 0; ixx < detailedNames.length; ixx++) {
               if (detailedFiles[ixx] != null) {
                  libFile = locateFileOnPath(detailedFiles[ixx], libPath);
                  if (libFile != null) {
                     error = detailedErrors[ixx];
                     break;
                  }
               }
            }

            if (libFile == null) {
               libFile = locateFileOnPath(file, libPath);
               if (libFile != null) {
                  error = baseError;
               }
            }

            if (libFile != null) {
               m_outInfo.println("ERROR - Unable to load the Wrapper's native library '" + libFile.getName() + "'.");
               m_outInfo.println("        The file is located on the path at the following location but");
               m_outInfo.println("        could not be loaded:");
               m_outInfo.println("          " + libFile.getAbsolutePath());
               m_outInfo.println("        Please verify that the file is both readable and executable by the");
               m_outInfo.println("        current user and that the file has not been corrupted in any way.");
               m_outInfo.println("        One common cause of this problem is running a 32-bit version");
               m_outInfo.println("        of the Wrapper with a 64-bit version of Java, or vice versa.");
               if (m_jvmBits > 0) {
                  m_outInfo.println("        This is a " + m_jvmBits + "-bit JVM.");
               } else {
                  m_outInfo.println("        The bit depth of this JVM could not be determined.");
               }

               m_outInfo.println("        Reported cause:");
               m_outInfo.println("          " + error);
            } else {
               m_outInfo.println("ERROR - Unable to load the Wrapper's native library because none of the");
               m_outInfo.println("        following files:");

               for (int ixxx = 0; ixxx < detailedNames.length; ixxx++) {
                  if (detailedFiles[ixxx] != null) {
                     m_outInfo.println("          " + detailedFiles[ixxx]);
                  }
               }

               m_outInfo.println("          " + file);
               m_outInfo.println("        could be located on the following java.library.path:");
               String pathSep = System.getProperty("path.separator");
               StringTokenizer st = new StringTokenizer(libPath, pathSep);

               while (st.hasMoreTokens()) {
                  File pathElement = new File(st.nextToken());
                  m_outInfo.println("          " + pathElement.getAbsolutePath());
               }

               m_outInfo.println("        Please see the documentation for the wrapper.java.library.path");
               m_outInfo.println("        configuration property.");
            }
         }

         m_outInfo.println();
      }
   }

   private static void verifyWrapperVersion() {
      if (isControlledByNativeWrapper()) {
         String wrapperVersion = System.getProperty("wrapper.version");
         if (wrapperVersion == null) {
            wrapperVersion = getRes().getString("unknown");
         }

         if (wrapperVersion.endsWith("-pro")) {
            wrapperVersion = wrapperVersion.substring(0, wrapperVersion.length() - 4);
         } else if (wrapperVersion.endsWith("-st")) {
            wrapperVersion = wrapperVersion.substring(0, wrapperVersion.length() - 3);
         }

         if (!WrapperInfo.getVersion().equals(wrapperVersion)) {
            m_outInfo.println(
               getRes()
                  .getString(
                     "ERROR - The version of the Wrapper which launched this JVM is \"{0}\"\n        while the version of the Wrapper jar file currently in use\n        is \"{1}\".",
                     wrapperVersion,
                     WrapperInfo.getVersion()
                  )
            );
            m_outInfo.println();
            m_wrapperVersionOk = false;
         } else {
            m_wrapperVersionOk = true;
         }
      }
   }

   private static void verifyNativeLibraryVersion() {
      String jniVersion;
      try {
         jniVersion = nativeGetLibraryVersion();
      } catch (Throwable var2) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("Call to nativeGetLibraryVersion() failed: {0}", var2));
         }

         jniVersion = getRes().getString("unknown");
      }

      String wrapperVersion = System.getProperty("wrapper.version");
      if (wrapperVersion == null) {
         wrapperVersion = getRes().getString("unknown");
      }

      if (!wrapperVersion.equals(jniVersion)) {
         m_outInfo.println(
            getRes()
               .getString(
                  "ERROR - The version of the Wrapper which launched this JVM is\n        \"{0}\" while the version of the native library\n        is \"{1}\".",
                  wrapperVersion,
                  jniVersion
               )
         );
         m_outInfo.println();
         m_libraryVersionOk = false;
      } else {
         m_libraryVersionOk = true;
      }
   }

   private static void checkTmpDir() {
      File tmpDir = new File(System.getProperty("java.io.tmpdir"));
      if (m_debug) {
         m_outDebug.println(getRes().getString("Java temporary directory: {0}", tmpDir));
      }

      boolean tmpDirCheck = getProperties().getProperty("wrapper.java.tmpdir.check", "TRUE").equalsIgnoreCase("TRUE");
      if (!tmpDirCheck) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("Validation of temporary directory disabled."));
         }
      } else {
         boolean tmpDirRequired = getProperties().getProperty("wrapper.java.tmpdir.required", "FALSE").equalsIgnoreCase("TRUE");
         boolean tmpDirWarnSilently = getProperties().getProperty("wrapper.java.tmpdir.warn_silently", "TRUE").equalsIgnoreCase("TRUE");
         Exception ex = null;

         try {
            tmpDir = tmpDir.getCanonicalFile();
            File tempFile = new File(tmpDir, "wrapper-" + System.currentTimeMillis() + "-" + getJavaPID());
            if (tempFile.createNewFile()) {
               if (!tempFile.delete()) {
                  m_outError.println("Unable to delete temporary file: " + tempFile);
               }
            } else if (m_debug) {
               m_outDebug.println("Unable to create temporary file: " + tempFile);
            }
         } catch (IOException var6) {
            ex = var6;
         } catch (SecurityException var7) {
            ex = var7;
         }

         if (ex != null) {
            if (tmpDirRequired) {
               m_outError.println(getRes().getString("Unable to write to the configured Java temporary directory: {0} : {1}", tmpDir, ex.toString()));
               m_outError.println(getRes().getString("Shutting down."));
               System.exit(1);
            } else {
               if (tmpDirWarnSilently) {
                  if (m_debug) {
                     m_outDebug.println(getRes().getString("Unable to write to the configured Java temporary directory: {0} : {1}", tmpDir, ex.toString()));
                  }
               } else {
                  m_outInfo.println(getRes().getString("Unable to write to the configured Java temporary directory: {0} : {1}", tmpDir, ex.toString()));
               }

               if (m_debug) {
                  m_outDebug.println(
                     getRes()
                        .getString(
                           "  The lack of a temp directory could lead to problems with features that store temporary data, including remote jar class loading."
                        )
                  );
                  m_outDebug.println(getRes().getString("  The Java temporary directory can be redefined with the java.io.tmpdir system property."));
               }
            }
         }
      }
   }

   private static WrapperResources loadWrapperResourcesInner(String domain, String folder, boolean makeActive) {
      if (isStandardEdition() && isNativeLibraryOk()) {
         if (folder == null) {
            folder = WrapperSystemPropertyUtil.getStringProperty("wrapper.lang.folder", "../lang");
         }

         return nativeLoadWrapperResources(domain, folder, makeActive);
      } else {
         return new WrapperResources();
      }
   }

   public static WrapperResources loadWrapperResources(String domain, String folder) {
      return loadWrapperResourcesInner(domain, folder, false);
   }

   public static String getVersion() {
      return WrapperInfo.getVersion();
   }

   public static String getBuildTime() {
      return WrapperInfo.getBuildTime();
   }

   public static int getJVMId() {
      return m_jvmId;
   }

   private static String[] parseCommandLine(String cmdLine) {
      ArrayList argList = new ArrayList();
      StringBuffer arg = new StringBuffer();
      boolean quoteMode = false;
      boolean escapeNextCharIfQuote = false;
      char[] c = cmdLine.toCharArray();

      for (int i = 0; i < cmdLine.length(); i++) {
         if (c[i] == '\\' && !escapeNextCharIfQuote) {
            escapeNextCharIfQuote = true;
         } else if (!Character.isWhitespace(c[i]) || quoteMode) {
            if (c[i] == '"') {
               if (!escapeNextCharIfQuote) {
                  quoteMode = !quoteMode;
                  escapeNextCharIfQuote = false;
               } else {
                  escapeNextCharIfQuote = false;
                  arg.append(c[i]);
               }
            } else if (c[i] == '\\') {
               if (escapeNextCharIfQuote) {
                  escapeNextCharIfQuote = false;
               }

               arg.append('\\');
            } else {
               if (escapeNextCharIfQuote) {
                  arg.append('\\');
                  escapeNextCharIfQuote = false;
               }

               arg.append(c[i]);
            }
         } else if (arg.length() > 0) {
            argList.add(arg.toString());
            arg.setLength(0);
         }
      }

      if (arg.length() > 0) {
         argList.add(arg.toString());
      }

      String[] args = new String[argList.size()];
      argList.toArray(args);
      return args;
   }

   public static WrapperProcess exec(String command) throws SecurityException, IOException, NullPointerException, IllegalArgumentException, WrapperJNIError, WrapperLicenseError, UnsatisfiedLinkError {
      return exec(command, new WrapperProcessConfig());
   }

   public static WrapperProcess exec(String command, WrapperProcessConfig config) throws SecurityException, IOException, NullPointerException, IllegalArgumentException, WrapperJNIError, WrapperLicenseError, UnsatisfiedLinkError {
      if (command != null && command.length() != 0) {
         return exec(null, command, config);
      } else {
         throw new IllegalArgumentException(getRes().getString("No command specified"));
      }
   }

   public static WrapperProcess exec(String[] cmdArray) throws SecurityException, IOException, NullPointerException, IndexOutOfBoundsException, IllegalArgumentException, WrapperJNIError, UnsatisfiedLinkError, WrapperLicenseError {
      return exec(cmdArray, new WrapperProcessConfig());
   }

   public static WrapperProcess exec(String[] cmdArray, WrapperProcessConfig config) throws SecurityException, IOException, NullPointerException, IndexOutOfBoundsException, IllegalArgumentException, WrapperJNIError, WrapperLicenseError, UnsatisfiedLinkError {
      return exec(cmdArray, null, config);
   }

   private static WrapperProcess exec(String[] cmdArray, String cmdLine, WrapperProcessConfig config) throws SecurityException, IOException, NullPointerException, IndexOutOfBoundsException, IllegalArgumentException, WrapperJNIError, WrapperLicenseError, UnsatisfiedLinkError {
      assertProfessionalEdition();
      if (cmdArray == null && cmdLine == null) {
         throw new NullPointerException(getRes().getString("No command specified"));
      } else if (cmdArray != null && cmdArray.length == 0) {
         throw new IndexOutOfBoundsException(getRes().getString("cmdArray is empty"));
      } else {
         if (cmdArray == null && cmdLine != null) {
            cmdArray = parseCommandLine(cmdLine);
         }

         if (config == null) {
            throw new NullPointerException(getRes().getString("config is null"));
         } else {
            SecurityManager sm = System.getSecurityManager();
            if (sm != null) {
               sm.checkExec(cmdArray[0]);
            }

            synchronized (WrapperManager.class) {
               m_runningExecs++;
            }

            WrapperProcess var22;
            try {
               if (!isNativeLibraryOk()) {
                  if (m_stopped) {
                     throw new WrapperJNIError("Wrapper native library shutting down.");
                  }

                  throw new WrapperJNIError("Wrapper native library not loaded.");
               }

               for (int i = 0; i < cmdArray.length; i++) {
                  if (cmdArray[i] == null) {
                     throw new NullPointerException(getRes().getString("cmdarray[{0}]: Invalid element (isNull).", new Integer(i)));
                  }
               }

               if (!m_windows && !new File(cmdArray[0]).exists()) {
                  boolean found = false;
                  String path = nativeWrapperGetEnv("PATH");
                  if (path != null) {
                     String[] paths = path.split(File.pathSeparator);

                     for (int ix = 0; ix < paths.length; ix++) {
                        File file = new File(paths[ix] + File.separator + cmdArray[0]);
                        if (file.exists()) {
                           cmdArray[0] = file.getPath();
                           found = true;
                           break;
                        }
                     }
                  }

                  if (!found) {
                     throw new IOException(getRes().getString("''{0}'' not found.", cmdArray[0]));
                  }
               }

               if (m_debug) {
                  for (int j = 0; j < cmdArray.length; j++) {
                     m_outDebug.println("args[" + j + "] = " + cmdArray[j]);
                  }
               }

               var22 = nativeExec(
                  cmdArray,
                  cmdLine,
                  config.setEnvironment(config.getEnvironment()),
                  WrapperSystemPropertyUtil.getBooleanProperty("wrapper.child.allowCWDOnSpawn", false)
               );
            } finally {
               synchronized (WrapperManager.class) {
                  m_runningExecs--;
                  if (m_runningExecs <= 0) {
                     WrapperManager.class.notifyAll();
                  }
               }
            }

            return var22;
         }
      }
   }

   public static boolean isNativeLibraryOk() {
      return m_libraryOK && !m_stopped;
   }

   static void assertProfessionalEdition() throws WrapperLicenseError {
      if (!m_libraryOK) {
         throw new WrapperLicenseError(
            getRes().getString("Requires that the Professional Edition native library be loaded.  Please check for errors earlier in the log.")
         );
      } else if (m_stopped) {
         throw new WrapperLicenseError(
            getRes()
               .getString("Requires that the Professional Edition native library be loaded, but it has already been unloaded as part of the shutdown process.")
         );
      } else if (!isProfessionalEdition()) {
         throw new WrapperLicenseError(getRes().getString("Requires the Professional Edition."));
      }
   }

   public static String getOS() {
      return m_os;
   }

   public static String getArch() {
      return m_arch;
   }

   public static boolean isWindows() {
      return m_windows;
   }

   public static boolean isMacOSX() {
      return m_macosx;
   }

   public static boolean isAIX() {
      return m_aix;
   }

   public static boolean isZOS() {
      return m_zos;
   }

   public static boolean isProfessionalEdition() {
      return m_professionalEdition;
   }

   public static boolean isStandardEdition() {
      return m_standardEdition;
   }

   public static void fireUserEvent(int eventNr) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperUserEventPermission("fireUserEvent", String.valueOf(eventNr)));
      }

      if (eventNr > 0 && eventNr <= 32767) {
         assertProfessionalEdition();
         sendCommand((byte)-115, String.valueOf(eventNr));
      } else {
         throw new IllegalArgumentException(getRes().getString("The user-event number must be in the range of 1-32767."));
      }
   }

   public static void setConsoleTitle(String title) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("setConsoleTitle"));
      }

      if (isNativeLibraryOk()) {
         nativeSetConsoleTitle(title);
      }
   }

   public static WrapperUser getUser(boolean groups) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("getUser"));
      }

      WrapperUser user = null;
      if (isNativeLibraryOk()) {
         user = nativeGetUser(groups);
      }

      return user;
   }

   public static WrapperUser getInteractiveUser(boolean groups) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("getInteractiveUser"));
      }

      WrapperUser user = null;
      if (isNativeLibraryOk()) {
         user = nativeGetInteractiveUser(groups);
      }

      return user;
   }

   public static Properties getProperties() {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("getProperties"));
      }

      return m_properties;
   }

   public static int getWrapperPID() {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("getWrapperPID"));
      }

      return WrapperSystemPropertyUtil.getIntProperty("wrapper.pid", 0);
   }

   public static int getJavaPID() {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("getJavaPID"));
      }

      return WrapperSystemPropertyUtil.getIntProperty("wrapper.java.pid", 0);
   }

   public static void requestThreadDump() {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("requestThreadDump"));
      }

      if (isNativeLibraryOk()) {
         nativeRequestThreadDump();
      } else {
         m_outInfo.println(getRes().getString("  wrapper library not loaded."));
      }
   }

   public static void appearHung() {
      if (m_disableTests) {
         throw new IllegalStateException(getRes().getString("Test methods have been disabled."));
      } else {
         SecurityManager sm = System.getSecurityManager();
         if (sm != null) {
            sm.checkPermission(new WrapperPermission("test.appearHung"));
         }

         m_outInfo.println(getRes().getString("WARNING: Making JVM appear to be hung..."));
         m_appearHung = true;
      }
   }

   public static void appearSlow(int slowSeconds) {
      if (m_disableTests) {
         throw new IllegalStateException(getRes().getString("Test methods have been disabled."));
      } else {
         SecurityManager sm = System.getSecurityManager();
         if (sm != null) {
            sm.checkPermission(new WrapperPermission("test.appearSlow"));
         }

         if (slowSeconds > 0) {
            m_outInfo.println(getRes().getString("WARNING: Making JVM appear to be slow using a delay of {0} seconds...", new Integer(slowSeconds)));
            m_slowSeconds = slowSeconds;
         } else if (m_slowSeconds > 0) {
            m_outInfo.println(getRes().getString("Resetting the JVM delayed response to normal..."));
            m_slowSeconds = 0;
         }
      }
   }

   /** @deprecated */
   public static void appearOrphan() {
   }

   public static void accessViolation() {
      if (m_disableTests) {
         throw new IllegalStateException(getRes().getString("Test methods have been disabled."));
      } else {
         SecurityManager sm = System.getSecurityManager();
         if (sm != null) {
            sm.checkPermission(new WrapperPermission("test.accessViolation"));
         }

         m_outInfo.println(getRes().getString("WARNING: Attempting to cause an access violation..."));

         try {
            Class c = Class.forName("java.lang.String");
            Method m = c.getDeclaredMethod((String)null, (Class<?>[])null);
         } catch (NoSuchMethodException var3) {
         } catch (Exception var4) {
            if (!(var4 instanceof NoSuchFieldException)) {
               var4.printStackTrace(m_outError);
            }
         }

         m_outInfo.println(getRes().getString("  Attempt to cause access violation failed.  JVM is still alive."));
      }
   }

   public static void accessViolationNative() {
      if (m_disableTests) {
         throw new IllegalStateException(getRes().getString("Test methods have been disabled."));
      } else {
         SecurityManager sm = System.getSecurityManager();
         if (sm != null) {
            sm.checkPermission(new WrapperPermission("test.accessViolationNative"));
         }

         m_outInfo.println(getRes().getString("WARNING: Attempting to cause an access violation..."));
         if (isNativeLibraryOk()) {
            accessViolationInner();
            m_outInfo.println(getRes().getString("  Attempt to cause access violation failed.  JVM is still alive."));
         } else {
            m_outInfo.println(getRes().getString("  wrapper library not loaded."));
         }
      }
   }

   public static void raiseExceptionNative(int code) {
      if (m_disableTests) {
         throw new IllegalStateException(getRes().getString("Test methods have been disabled."));
      } else {
         SecurityManager sm = System.getSecurityManager();
         if (sm != null) {
            sm.checkPermission(new WrapperPermission("test.raiseExceptionNative"));
         }

         m_outInfo.println(getRes().getString("WARNING: Attempting to raise an exception in native code..."));
         if (isNativeLibraryOk()) {
            nativeRaiseExceptionInner(code);
            m_outInfo.println(getRes().getString("  Attempt to raise a native exception failed.  JVM is still alive."));
         } else {
            m_outInfo.println(getRes().getString("  wrapper library not loaded."));
         }
      }
   }

   public static void raiseFailFastExceptionNative() {
      if (m_disableTests) {
         throw new IllegalStateException(getRes().getString("Test methods have been disabled."));
      } else {
         SecurityManager sm = System.getSecurityManager();
         if (sm != null) {
            sm.checkPermission(new WrapperPermission("test.raiseFailFastExceptionNative"));
         }

         m_outInfo.println(getRes().getString("WARNING: Attempting to raise a fail fast exception in native code..."));
         if (isNativeLibraryOk()) {
            nativeRaiseFailFastExceptionInner();
            m_outInfo.println(getRes().getString("  Attempt to raise a native fail fast exception failed.  JVM is still alive."));
         } else {
            m_outInfo.println(getRes().getString("  wrapper library not loaded."));
         }
      }
   }

   public static boolean isControlledByNativeWrapper() {
      return m_key != null;
   }

   public static boolean isLaunchedAsService() {
      return m_service;
   }

   public static boolean isIgnoreUserLogoffs() {
      return m_ignoreUserLogoffs;
   }

   public static boolean isDebugEnabled() {
      return m_debug;
   }

   static boolean isLoggingFinalizers() {
      return m_logFinalizer;
   }

   public static void start(WrapperListener listener, String[] args) {
      AccessController.doPrivileged(new WrapperManager$5(listener, args));
   }

   private static void privilegedStart(WrapperListener listener, String[] args) {
      checkSecurityManager();
      if (args == null) {
         args = new String[0];
      }

      if (m_debug) {
         StringBuffer sb = new StringBuffer();
         sb.append("args[");

         for (int i = 0; i < args.length; i++) {
            if (i > 0) {
               sb.append(", ");
            }

            sb.append("\"");
            sb.append(args[i]);
            sb.append("\"");
         }

         sb.append("]");
         m_outDebug.println(
            getRes()
               .getString(
                  "{0} called by thread: {1}",
                  "WrapperManager.start(a " + listener.getClass().getName() + ", " + sb.toString() + ")",
                  Thread.currentThread().getName()
               )
         );
      }

      synchronized (WrapperManager.class) {
         if (m_disposed) {
            throw new IllegalStateException(getRes().getString("WrapperManager has already been disposed."));
         } else if (m_listener != null) {
            throw new IllegalStateException(getRes().getString("WrapperManager has already been started with a WrapperListener."));
         } else if (listener == null) {
            throw new IllegalStateException(getRes().getString("A WrapperListener must be specified."));
         } else {
            m_listener = listener;
            m_args = args;
            if (m_debug) {
               Thread thisThread = Thread.currentThread();
               m_outDebug.println(getRes().getString("Initial thread: {0} Priority: {1}", thisThread.getName(), new Integer(thisThread.getPriority())));
            }

            startRunner();
            if (!isControlledByNativeWrapper()) {
               startInner(true);
            }
         }
      }
   }

   public static boolean isShuttingDown() {
      return m_stopping;
   }

   public static void requestShutdownLock() throws WrapperShuttingDownException {
      synchronized (WrapperManager.class) {
         if (m_stopping) {
            throw new WrapperShuttingDownException();
         } else {
            Thread thisThread = Thread.currentThread();
            WrapperManager.ShutdownLock lock = (WrapperManager.ShutdownLock)m_shutdownLockMap.get(thisThread);
            if (lock == null) {
               lock = new WrapperManager.ShutdownLock(thisThread, null);
               m_shutdownLockMap.put(thisThread, lock);
            }

            lock.m_count++;
            m_shutdownLocks++;
            if (m_debug) {
               m_outDebug.println(
                  getRes()
                     .getString(
                        "{0} called by thread: {1} (New thread lock count: {2}, total lock count: {3})",
                        "WrapperManager.requestShutdownLock()",
                        thisThread.getName(),
                        new Integer(lock.m_count),
                        new Integer(m_shutdownLocks)
                     )
               );
            }
         }
      }
   }

   public static void releaseShutdownLock() throws IllegalStateException {
      synchronized (WrapperManager.class) {
         Thread thisThread = Thread.currentThread();
         WrapperManager.ShutdownLock lock = (WrapperManager.ShutdownLock)m_shutdownLockMap.get(thisThread);
         if (lock == null) {
            throw new IllegalStateException(getRes().getString("requestShutdownLock was not called from this thread."));
         } else {
            lock.m_count--;
            m_shutdownLocks--;
            if (m_debug) {
               m_outDebug.println(
                  getRes()
                     .getString(
                        "{0} called by thread: {1} (New thread lock count: {2}, total lock count: {3})",
                        "WrapperManager.releaseShutdownLock()",
                        thisThread.getName(),
                        new Integer(lock.m_count),
                        new Integer(m_shutdownLocks)
                     )
               );
            }

            if (lock.m_count <= 0) {
               m_shutdownLockMap.remove(thisThread);
            }

            WrapperManager.class.notify();
         }
      }
   }

   private static void waitForShutdownLocks() {
      synchronized (WrapperManager.class) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("wait for {0} shutdown locks to be released.", new Integer(m_shutdownLocks)));
         }

         while (m_shutdownLocks > 0) {
            try {
               WrapperManager.class.wait(5000L);
            } catch (InterruptedException var3) {
            }

            if (m_shutdownLocks > 0) {
               m_outInfo.println(getRes().getString("Waiting for {0} shutdown locks to be released...", new Integer(m_shutdownLocks)));
            }
         }
      }
   }

   public static void restart() throws SecurityException {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("restart"));
      }

      m_stoppingInit = true;
      if (m_debug) {
         m_outDebug.println(getRes().getString("{0} called by thread: {1}", "WrapperManager.restart()", Thread.currentThread().getName()));
      }

      restartInner();
   }

   public static void restartAndReturn() throws SecurityException {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("restart"));
      }

      m_stoppingInit = true;
      synchronized (WrapperManager.class) {
         if (m_stopping) {
            if (m_debug) {
               m_outDebug.println(
                  getRes().getString("{0} called by thread: {1} (already stopping)", "WrapperManager.restartAndReturn()", Thread.currentThread().getName())
               );
            }

            return;
         }

         if (m_debug) {
            m_outDebug.println(getRes().getString("{0} called by thread: {1}", "WrapperManager.restartAndReturn()", Thread.currentThread().getName()));
         }
      }

      Thread restarter = new WrapperManager$6("Wrapper-Restarter");
      restarter.setDaemon(false);
      restarter.start();
   }

   private static void restartInner() {
      boolean stopping;
      synchronized (WrapperManager.class) {
         stopping = m_stopping;
         if (!stopping) {
            m_stopping = true;
         }
      }

      if (!stopping) {
         sendCommand((byte)102, "restart");
      }

      try {
         Thread.sleep(1000L);
      } catch (InterruptedException var3) {
      }

      AccessController.doPrivileged(new WrapperManager$7());
   }

   public static void stop(int exitCode) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("stop"));
      }

      m_stoppingInit = true;
      if (m_debug) {
         m_outDebug.println(getRes().getString("{0} called by thread: {1}", "WrapperManager.stop(" + exitCode + ")", Thread.currentThread().getName()));
      }

      stopCommon(exitCode, 1000);
      AccessController.doPrivileged(new WrapperManager$8(exitCode));
   }

   public static void stopAndReturn(int exitCode) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("stop"));
      }

      m_stoppingInit = true;
      synchronized (WrapperManager.class) {
         if (m_stopping) {
            if (m_debug) {
               m_outDebug.println(
                  getRes()
                     .getString(
                        "{0} called by thread: {1} (already stopping)", "WrapperManager.stopAndReturn(" + exitCode + ")", Thread.currentThread().getName()
                     )
               );
            }

            return;
         }

         if (m_debug) {
            m_outDebug.println(
               getRes().getString("{0} called by thread: {1}", "WrapperManager.stopAndReturn(" + exitCode + ")", Thread.currentThread().getName())
            );
         }
      }

      Thread stopper = new WrapperManager$9("Wrapper-Stopper", exitCode);
      stopper.setDaemon(false);
      stopper.start();
   }

   public static void stopImmediate(int exitCode) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("stopImmediate"));
      }

      if (m_debug) {
         m_outDebug.println(getRes().getString("{0} called by thread: {1}", "WrapperManager.stopImmediate(" + exitCode + ")", Thread.currentThread().getName()));
      }

      stopCommon(exitCode, 250);
      signalStopped(exitCode);
      if (m_debug) {
         m_outDebug.println(getRes().getString("WrapperManager stopped due to {0}", getRes().getString("Halt")));
      }

      m_stopped = true;
      Runtime.getRuntime().halt(exitCode);
   }

   public static void signalStarting(int waitHint) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("signalStarting"));
      }

      sendCommand((byte)105, Integer.toString(waitHint));
   }

   public static void signalStopping(int waitHint) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("signalStopping"));
      }

      m_stopping = true;
      sendCommand((byte)104, Integer.toString(waitHint));
   }

   public static void signalStopped(int exitCode) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("signalStopped"));
      }

      m_stopping = true;
      sendCommand((byte)107, Integer.toString(exitCode));

      try {
         Thread.sleep(250L);
      } catch (InterruptedException var3) {
      }
   }

   public static boolean hasShutdownHookBeenTriggered() {
      return m_hookTriggered;
   }

   public static void suspendTimeouts(int seconds) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("suspendTimeouts"));
      }

      if (isStandardEdition()) {
         if (seconds < 1) {
            throw new IllegalArgumentException(getRes().getString("The specified number of seconds is invalid."));
         }

         if (seconds > 32767) {
            seconds = 32767;
         }

         sendCommand((byte)-112, Integer.toString(seconds));
      }
   }

   public static void resumeTimeouts() {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("resumeTimeouts"));
      }

      if (isStandardEdition()) {
         sendCommand((byte)-111, "");
      }
   }

   public static void log(int logLevel, String message) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("log"));
      }

      if (logLevel < 1 || logLevel > 8) {
         throw new IllegalArgumentException(getRes().getString("The specified logLevel is not valid."));
      } else if (message == null) {
         throw new IllegalArgumentException(getRes().getString("The message parameter can not be null."));
      } else {
         if (m_lowLogLevel <= logLevel) {
            sendCommand((byte)(116 + logLevel), message);
         }
      }
   }

   public static WrapperWin32Service[] listServices() throws SecurityException {
      SecurityManager sm = System.getSecurityManager();
      if (sm == null) {
         throw new SecurityException(getRes().getString("A SecurityManager has not yet been set."));
      } else {
         sm.checkPermission(new WrapperPermission("listServices"));
         return isNativeLibraryOk() ? nativeListServices() : null;
      }
   }

   public static WrapperWin32Service sendServiceControlCode(String serviceName, int controlCode) throws WrapperServiceException, SecurityException {
      SecurityManager sm = System.getSecurityManager();
      if (sm == null) {
         throw new SecurityException(getRes().getString("A SecurityManager has not yet been set."));
      } else {
         String action;
         switch (controlCode) {
            case 1:
               action = WrapperServicePermission.ACTION_STOP;
               break;
            case 2:
               action = WrapperServicePermission.ACTION_PAUSE;
               break;
            case 3:
               action = WrapperServicePermission.ACTION_CONTINUE;
               break;
            case 4:
               action = WrapperServicePermission.ACTION_INTERROGATE;
               break;
            case 65536:
               action = WrapperServicePermission.ACTION_START;
               break;
            default:
               if (controlCode < 128 || controlCode > 255) {
                  throw new IllegalArgumentException(getRes().getString("The specified controlCode is invalid."));
               }

               action = WrapperServicePermission.ACTION_USER_CODE;
         }

         sm.checkPermission(new WrapperServicePermission(serviceName, action));
         WrapperWin32Service service = null;
         if (isNativeLibraryOk()) {
            service = nativeSendServiceControlCode(serviceName, controlCode);
         }

         return service;
      }
   }

   public static void addWrapperEventListener(WrapperEventListener listener, long mask) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         StringBuffer sb = new StringBuffer();
         boolean first = true;
         if ((mask & 1L) != 0L) {
            first = false;
            sb.append(WrapperEventPermission.EVENT_TYPE_SERVICE);
         }

         if ((mask & 2L) != 0L) {
            if (first) {
               first = false;
            } else {
               sb.append(",");
            }

            sb.append(WrapperEventPermission.EVENT_TYPE_CONTROL);
         }

         if ((mask & 8L) != 0L) {
            if (first) {
               first = false;
            } else {
               sb.append(",");
            }

            sb.append(WrapperEventPermission.EVENT_TYPE_REMOTE_CONTROL);
         }

         if ((mask & -1152921504606846976L) != 0L) {
            if (first) {
               first = false;
            } else {
               sb.append(",");
            }

            sb.append(WrapperEventPermission.EVENT_TYPE_CORE);
         }

         sm.checkPermission(new WrapperEventPermission(sb.toString()));
      }

      synchronized (WrapperManager.class) {
         WrapperManager.WrapperEventListenerMask listenerMask = new WrapperManager.WrapperEventListenerMask(null);
         listenerMask.m_listener = listener;
         listenerMask.m_mask = mask;
         m_wrapperEventListenerMaskList.add(listenerMask);
         m_wrapperEventListenerMasks = null;
      }

      updateWrapperEventListenerFlags();
   }

   public static void removeWrapperEventListener(WrapperEventListener listener) {
      SecurityManager sm = System.getSecurityManager();
      if (sm != null) {
         sm.checkPermission(new WrapperPermission("removeWrapperEventListener"));
      }

      synchronized (WrapperManager.class) {
         Iterator iter = m_wrapperEventListenerMaskList.iterator();

         while (iter.hasNext()) {
            WrapperManager.WrapperEventListenerMask listenerMask = (WrapperManager.WrapperEventListenerMask)iter.next();
            if (listenerMask.m_listener == listener) {
               iter.remove();
               m_wrapperEventListenerMasks = null;
               break;
            }
         }
      }

      updateWrapperEventListenerFlags();
   }

   public static File getWrapperLogFile() {
      File logFile = m_logFile;
      if (logFile == null) {
         throw new IllegalStateException(getRes().getString("Not yet initialized."));
      } else {
         return logFile;
      }
   }

   private WrapperManager() {
   }

   private static void checkSecurityManager() {
      if (!m_securityManagerChecked) {
         SecurityManager securityManager = System.getSecurityManager();
         if (securityManager != null) {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Detected a SecurityManager: {0} ", securityManager.getClass().getName()));
            }

            try {
               securityManager.checkPermission(new AllPermission());
            } catch (SecurityException var2) {
               m_outDebug.println();
               m_outDebug.println(getRes().getString("WARNING - Detected that a SecurityManager has been installed but the "));
               m_outDebug.println(getRes().getString("          wrapper.jar has not been granted the java.security.AllPermission"));
               m_outDebug.println(getRes().getString("          permission.  This will most likely result in SecurityExceptions"));
               m_outDebug.println(getRes().getString("          being thrown by the Wrapper."));
               m_outDebug.println();
            }

            m_securityManagerChecked = true;
         }
      }
   }

   private static WrapperManager.WrapperEventListenerMask[] getWrapperEventListenerMasks() {
      WrapperManager.WrapperEventListenerMask[] listenerMasks = m_wrapperEventListenerMasks;
      if (listenerMasks == null) {
         synchronized (WrapperManager.class) {
            if (listenerMasks == null) {
               listenerMasks = new WrapperManager.WrapperEventListenerMask[m_wrapperEventListenerMaskList.size()];
               m_wrapperEventListenerMaskList.toArray(listenerMasks);
               m_wrapperEventListenerMasks = listenerMasks;
            }
         }
      }

      return listenerMasks;
   }

   private static void updateWrapperEventListenerFlags() {
      boolean core = false;
      WrapperManager.WrapperEventListenerMask[] listenerMasks = getWrapperEventListenerMasks();

      for (int i = 0; i < listenerMasks.length; i++) {
         long mask = listenerMasks[i].m_mask;
         core |= (mask & -1152921504606846976L) != 0L;
      }

      m_produceCoreEvents = core;
   }

   private static void fireWrapperEvent(WrapperEvent event) {
      long eventMask = event.getFlags();
      WrapperManager.WrapperEventListenerMask[] listenerMasks = getWrapperEventListenerMasks();

      for (int i = 0; i < listenerMasks.length; i++) {
         long listenerMask = listenerMasks[i].m_mask;
         if ((listenerMask & eventMask) != 0L) {
            WrapperEventListener listener = listenerMasks[i].m_listener;

            try {
               listener.fired(event);
            } catch (Throwable var9) {
               m_outError.println(getRes().getString("Encountered an uncaught exception while notifying WrapperEventListener of an event:"));
               var9.printStackTrace(m_outError);
            }
         }
      }
   }

   private static void stopCommon(int exitCode, int delay) {
      boolean stopping;
      synchronized (WrapperManager.class) {
         stopping = m_stopping;
         if (!stopping) {
            m_stopping = true;
         }
      }

      if (!stopping) {
         sendCommand((byte)101, Integer.toString(exitCode));
         if (delay > 0) {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Pausing for {0}ms to allow a clean shutdown...", new Integer(delay)));
            }

            try {
               Thread.sleep(delay);
            } catch (InterruptedException var5) {
            }
         }
      }
   }

   private static void dispose() {
      synchronized (WrapperManager.class) {
         m_disposed = true;
         closeBackend();

         try {
            Thread.sleep(500L);
         } catch (InterruptedException var3) {
         }

         if (isNativeLibraryOk()) {
            nativeDispose(m_debug);
         }
      }
   }

   private static void startCompleted() {
      m_startedTicks = getTicks();
      m_startupRunner = null;
      checkSecurityManager();
      signalStarted();
      WrapperManager.class.notifyAll();
   }

   private static void startInner(boolean block) {
      m_starting = true;
      checkTmpDir();
      if (m_listener == null) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("No WrapperListener has been set.  Nothing to start."));
         }

         startCompleted();
      } else {
         if (m_debug) {
            m_outDebug.println(getRes().getString("calling WrapperListener.start()"));
         }

         Integer[] resultF = new Integer[1];
         Throwable[] tF = new Throwable[1];
         Thread startRunner = new WrapperManager$11("WrapperListener_start_runner", resultF, tF);
         startRunner.setDaemon(false);
         startRunner.start();
         if (block) {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Waiting for WrapperListener.start runner thread to complete."));
            }

            while (startRunner != null && startRunner.isAlive()) {
               try {
                  WrapperManager.class.wait();
               } catch (InterruptedException var5) {
               }
            }
         }
      }
   }

   private static void shutdownJVM(int exitCode) {
      if (m_debug) {
         m_outDebug.println(getRes().getString("shutdownJVM({0}) Thread: {1}", new Integer(exitCode), Thread.currentThread().getName()));
      }

      waitForShutdownLocks();
      signalStopped(exitCode);
      dispose();
      m_shutdownJVMComplete = true;
      if (Thread.currentThread() != m_hook) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("calling System.exit({0})", new Integer(exitCode)));
         }

         safeSystemExit(exitCode);
      }
   }

   private static void safeSystemExit(int exitCode) {
      if (m_debug) {
         m_outDebug.println(getRes().getString("WrapperManager stopped due to {0}", getRes().getString("System Exit")));
      }

      m_stopped = true;

      try {
         System.exit(exitCode);
      } catch (IllegalThreadStateException var2) {
         m_outError.println(getRes().getString("Attempted System.exit({0}) call failed: {1}", new Integer(exitCode), var2.toString()));
         m_outError.println(getRes().getString("   Trying Runtime.halt({0})", new Integer(exitCode)));
         Runtime.getRuntime().halt(exitCode);
      }
   }

   private static void privilegedStopInner(int exitCode) {
      if (Thread.currentThread() == m_commRunner) {
         Thread stopper = new WrapperManager$12("Wrapper-Stopper", exitCode);
         stopper.setDaemon(true);
         stopper.start();
         synchronized (WrapperManager.class) {
            while (!m_stopping) {
               if (m_debug) {
                  m_outDebug.println(getRes().getString("Waiting for Stopper thread..."));
               }

               try {
                  WrapperManager.class.wait(50L);
               } catch (InterruptedException var6) {
               }
            }
         }
      } else {
         boolean block;
         synchronized (WrapperManager.class) {
            m_stopping = true;
            if (m_stoppingThread == null) {
               m_stoppingThread = Thread.currentThread();
               block = false;
            } else {
               if (Thread.currentThread() == m_stoppingThread) {
                  throw new IllegalStateException(getRes().getString("WrapperManager.stop() can not be called recursively."));
               }

               block = true;
            }
         }

         if (block) {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Thread, {0}, waiting for the JVM to exit.", Thread.currentThread().getName()));
               if (Thread.currentThread() == m_hook && !m_hookRemoveFailed) {
                  m_outDebug.println(
                     getRes()
                        .getString(
                           "System.exit appears to have been called from within the\n  WrapperListener.stop() method.  If possible the application\n  should be modified to avoid this behavior.\n  To avoid a deadlock, this thread will only wait 5 seconds\n  for the application to shutdown.  This may result in the\n  application failing to shutdown completely before the JVM\n  exits.  Removing the offending System.exit call will\n  resolve this."
                        )
                  );
               }
            }

            int loops = 0;
            int wait = 50;

            while (true) {
               try {
                  Thread.sleep(wait);
               } catch (InterruptedException var8) {
               }

               if (Thread.currentThread() == m_hook && (m_shutdownJVMComplete || loops > 5000 / wait)) {
                  if (!m_shutdownJVMComplete && m_debug) {
                     m_outDebug.println(getRes().getString("Thread, {0}, continuing after 5 seconds.", Thread.currentThread().getName()));
                  }

                  signalStopped(m_exitCode);
                  return;
               }

               loops++;
            }
         } else {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Thread, {0}, handling the shutdown process.", Thread.currentThread().getName()));
            }

            m_exitCode = exitCode;
            if (Thread.currentThread() != m_hook && !m_hookTriggered && m_hook != null) {
               try {
                  Runtime.getRuntime().removeShutdownHook(m_hook);
               } catch (AccessControlException var11) {
                  m_outError.println(getRes().getString("Unable to remove the Wrapper''s shutdownhook: {0}", var11));
                  m_hookRemoveFailed = true;
               }
            }

            int code = exitCode;
            if (m_listenerForceStop && m_starting || m_started) {
               if (m_listener == null) {
                  if (m_debug) {
                     m_outDebug.println(getRes().getString("No WrapperListener has been set.  Nothing to stop."));
                  }
               } else {
                  if (m_debug) {
                     m_outDebug.println(getRes().getString("calling listener.stop()"));
                  }

                  if (!Thread.currentThread().isDaemon()) {
                     try {
                        code = m_listener.stop(code);
                     } catch (Throwable var9) {
                        m_outError.println(getRes().getString("Error in WrapperListener.stop callback."));
                        var9.printStackTrace(m_outError);
                     }
                  } else {
                     Integer[] codeF = new Integer[]{new Integer(exitCode)};
                     Thread stopRunner = new WrapperManager$13("WrapperListener_stop_runner", codeF);
                     stopRunner.setDaemon(false);
                     stopRunner.start();
                     if (m_debug) {
                        m_outDebug.println(getRes().getString("Waiting for WrapperListener.stop runner thread to complete."));
                     }

                     while (stopRunner != null && stopRunner.isAlive()) {
                        try {
                           stopRunner.join();
                           stopRunner = null;
                        } catch (InterruptedException var10) {
                        }
                     }

                     code = codeF[0];
                  }

                  if (m_debug) {
                     m_outDebug.println(getRes().getString("returned from listener.stop() -> {0}", new Integer(code)));
                  }
               }
            }

            shutdownJVM(code);
         }
      }
   }

   private static void signalStarted() {
      sendCommand((byte)106, "");
      m_started = true;
   }

   private static void controlEvent(int event) {
      String eventName;
      boolean ignore;
      switch (event) {
         case 200:
            eventName = "WRAPPER_CTRL_C_EVENT";
            ignore = m_ignoreSignals;
            break;
         case 201:
            eventName = "WRAPPER_CTRL_CLOSE_EVENT";
            ignore = m_ignoreSignals;
            break;
         case 202:
            eventName = "WRAPPER_CTRL_LOGOFF_EVENT";
            ignore = false;
            break;
         case 203:
            eventName = "WRAPPER_CTRL_SHUTDOWN_EVENT";
            ignore = false;
            break;
         case 204:
            eventName = "WRAPPER_CTRL_TERM_EVENT";
            ignore = m_ignoreSignals;
            break;
         case 205:
            eventName = "WRAPPER_CTRL_HUP_EVENT";
            ignore = m_ignoreSignals;
            break;
         case 206:
            eventName = "WRAPPER_CTRL_USR1_EVENT";
            ignore = m_ignoreSignals;
            break;
         case 207:
            eventName = "WRAPPER_CTRL_USR2_EVENT";
            ignore = m_ignoreSignals;
            break;
         default:
            eventName = getRes().getString("Unexpected event: {0}", new Integer(event));
            ignore = false;
      }

      WrapperControlEvent controlEvent = new WrapperControlEvent(event, eventName);
      if (ignore) {
         controlEvent.consume();
      }

      fireWrapperEvent(controlEvent);
      if (ignore) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("Ignoring control event({0})", eventName));
         }
      } else if (controlEvent.isConsumed()) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("Control event({0}) was consumed by user listener.", eventName));
         }
      } else {
         if (m_debug) {
            m_outDebug.println(getRes().getString("Processing control event({0})", eventName));
         }

         if (m_listener != null) {
            try {
               m_listener.controlEvent(event);
            } catch (Throwable var5) {
               m_outError.println(getRes().getString("Error in WrapperListener.controlEvent callback."));
               var5.printStackTrace(m_outError);
            }
         } else {
            stop(0);
         }
      }
   }

   private static void readProperties(String rawProps) {
      WrapperProperties properties = new WrapperProperties();
      int len = rawProps.length();
      int first = 0;

      while (first < len) {
         StringBuffer sb = new StringBuffer();
         boolean foundEnd = false;

         do {
            int pos = rawProps.indexOf(PROPERTY_SEPARATOR, first);
            if (pos >= 0) {
               if (pos > 0) {
                  sb.append(rawProps.substring(first, pos));
               }

               if (pos < len - 1) {
                  if (rawProps.charAt(pos + 1) == PROPERTY_SEPARATOR) {
                     sb.append(PROPERTY_SEPARATOR);
                     first = pos + 2;
                  } else {
                     foundEnd = true;
                     first = pos + 1;
                  }
               } else {
                  foundEnd = true;
                  first = pos + 1;
               }
            } else {
               sb.append(rawProps.substring(first));
               foundEnd = true;
               first = len;
            }
         } while (!foundEnd);

         String property = sb.toString();
         int pos = property.indexOf(61);
         if (pos > 0) {
            String key = property.substring(0, pos);
            String value;
            if (pos < property.length() - 1) {
               value = property.substring(pos + 1);
            } else {
               value = "";
            }

            properties.setProperty(key, value);
            if (key.equals("wrapper.ignore_user_logoffs")) {
               m_ignoreUserLogoffs = value.equalsIgnoreCase("true");
            }
         }
      }

      properties.lock();
      m_properties = properties;
   }

   private static synchronized void openBackendSocket() {
      if (m_debug) {
         m_outDebug.println(getRes().getString("Open socket to Wrapper...{0}", Thread.currentThread().getName()));
      }

      InetAddress iNetAddress;
      try {
         iNetAddress = InetAddress.getByName(m_wrapperPortAddress);
      } catch (UnknownHostException var9) {
         m_outError.println(getRes().getString("Unable to resolve localhost name: {0}", var9));
         m_outError.println(getRes().getString("Exiting JVM..."));
         stop(1);
         return;
      }

      boolean connected = false;
      int tryPort;
      boolean fixedPort;
      if (m_jvmPort >= 0) {
         tryPort = m_jvmPort;
         fixedPort = true;
      } else {
         tryPort = m_jvmPortMin;
         fixedPort = false;
      }

      SocketException causeException = null;

      do {
         int portStatus;
         if (isNativeLibraryOk()) {
            try {
               portStatus = nativeGetPortStatus(tryPort, m_wrapperPortAddress, m_backendType == 2 ? 1 : 0);
            } catch (UnsatisfiedLinkError var8) {
               m_outError.println(getRes().getString("Unable to precheck status of port {0} due to: {1}", new Integer(tryPort), var8.toString()));
               portStatus = -1;
            }
         } else {
            portStatus = -1;
         }

         if (portStatus <= 0) {
            try {
               m_backendSocket = new Socket(iNetAddress, m_port, iNetAddress, tryPort);
               if (m_debug) {
                  m_outDebug.println(getRes().getString("Opened Socket from {0} to {1}", new Integer(tryPort), new Integer(m_port)));
               }

               connected = true;
               break;
            } catch (SocketException var11) {
               String eMessage = var11.getMessage();
               if (var11 instanceof ConnectException) {
                  m_outError.println(getRes().getString("Failed to connect to the Wrapper at port {0}. Cause: {1}", new Integer(m_port), var11));
                  m_outError.println("Exiting JVM...");
                  stopImmediate(1);
                  m_backendSocket = null;
                  return;
               }

               if (!(var11 instanceof BindException)
                  && (eMessage == null || eMessage.indexOf("errno: 48") < 0 && eMessage.indexOf("Address already in use") < 0)
                  && eMessage.indexOf("Unrecognized Windows Sockets error: 0: JVM_Bind") < 0) {
                  m_outError.println(getRes().getString("Unexpected exception opening backend socket: {0}", var11));
                  m_backendSocket = null;
                  return;
               }

               if (m_debug) {
                  m_outDebug.println(getRes().getString("Unable to open socket to Wrapper from port {0}, already in use.", new Integer(tryPort)));
               }

               if (causeException == null) {
                  causeException = var11;
               }
            } catch (IOException var12) {
               m_outError.println(getRes().getString("Unable to open backend socket: {0}", var12));
               m_backendSocket = null;
               return;
            }
         } else if (m_debug) {
            m_outDebug.println(
               getRes().getString("Unable to open socket to Wrapper from port {0}, already in use. ({1})", new Integer(tryPort), Integer.toString(portStatus))
            );
         }

         if (fixedPort) {
            tryPort = m_jvmPortMin;
            fixedPort = false;
         } else {
            tryPort++;
         }
      } while (tryPort <= m_jvmPortMax);

      if (connected) {
         if (m_jvmPort >= 0 && m_jvmPort != tryPort) {
            m_outInfo.println(getRes().getString("Port {0} already in use, using port {1} instead.", new Integer(m_jvmPort), new Integer(tryPort)));
         }
      } else {
         String causeMessage;
         if (causeException == null) {
            causeMessage = getRes().getString("Port already in use.");
         } else {
            causeMessage = causeException.toString();
         }

         if (m_jvmPortMax > m_jvmPortMin) {
            m_outError.println(
               getRes()
                  .getString(
                     "Failed to connect to the Wrapper at port {0} by binding to any ports in the range {1} to {2}.  Cause: {3}",
                     new Integer(m_port),
                     new Integer(m_jvmPortMin),
                     new Integer(m_jvmPortMax),
                     causeMessage
                  )
            );
         } else {
            m_outError.println(
               getRes()
                  .getString(
                     "Failed to connect to the Wrapper at port {0} by binding to port {1}.  Cause: {2}",
                     new Integer(m_port),
                     new Integer(m_jvmPortMin),
                     causeMessage
                  )
            );
         }

         m_outError.println(getRes().getString("Exiting JVM..."));
         stopImmediate(1);
      }

      try {
         m_backendSocket.setTcpNoDelay(true);
         if (m_soTimeout >= 0) {
            if (m_debug) {
               m_outDebug.println(
                  getRes()
                     .getString("Setting backend socket SO_TIMEOUT to {0}ms from {1}ms.", new Integer(m_soTimeout), new Integer(m_backendSocket.getSoTimeout()))
               );
            }

            m_backendSocket.setSoTimeout(m_soTimeout);
         }

         m_backendOS = m_backendSocket.getOutputStream();
         m_backendIS = m_backendSocket.getInputStream();
      } catch (IOException var10) {
         m_outError.println(var10);
         closeBackend();
         return;
      }

      m_backendConnected = true;
   }

   private static synchronized void openBackendPipe() {
      String s;
      if (isWindows()) {
         s = "\\\\.\\pipe\\wrapper-" + getWrapperPID() + "-" + getJVMId();
      } else {
         s = "/tmp/wrapper-" + getWrapperPID() + "-" + getJVMId();
      }

      try {
         m_backendIS = new FileInputStream(new File(s + "-out"));
         m_backendOS = new FileOutputStream(new File(s + "-in"));
      } catch (IOException var2) {
         m_outInfo.println("write error " + var2);
         var2.printStackTrace();
         closeBackend();
         return;
      } catch (Exception var3) {
         var3.printStackTrace();
         closeBackend();
         return;
      }

      m_backendConnected = true;
   }

   private static synchronized void openBackend() {
      m_backendConnected = false;
      if (m_backendType == 4) {
         openBackendPipe();
      } else {
         openBackendSocket();
      }

      if (!m_backendConnected) {
         m_outError.println(getRes().getString("The backend could not be initialized.  Restart to resync with the Wrapper."));
         restart();
      } else {
         sendCommand((byte)110, m_key);
         if (m_pendingStopMessage != null) {
            m_outDebug.println(getRes().getString("Resend pending packet {0} : {1}", getPacketCodeName((byte)101), m_pendingStopMessage));
            sendCommand((byte)101, m_pendingStopMessage);
            m_pendingStopMessage = null;
         }
      }
   }

   private static synchronized void closeBackend() {
      if (m_backendConnected) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("Closing backend connection."));
         }

         long start = System.currentTimeMillis();

         while (m_runningExecs > 0) {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Waiting for {0} threads to finish launching child processes...", new Integer(m_runningExecs)));
            }

            try {
               WrapperManager.class.wait(1000L);
            } catch (InterruptedException var5) {
            }

            if (System.currentTimeMillis() - start > 30000L) {
               m_outError.println(getRes().getString("Timed out waiting for {0} threads to finish launching child processes.", new Integer(m_runningExecs)));
               break;
            }
         }

         m_backendConnected = false;
         Thread commRunner = m_commRunner;
         if (commRunner != null) {
            try {
               commRunner.interrupt();
            } catch (SecurityException var4) {
               m_outError.println(getRes().getString("Failed to interrupt communications thread: {0}", var4.getMessage()));
            }
         }
      }

      if (m_backendOS != null) {
         try {
            m_backendOS.close();
         } catch (IOException var7) {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Unable to close backend output stream: {0}", var7.toString()));
            }
         }

         m_backendOS = null;
      }

      if (m_backendIS != null) {
         m_backendIS = null;
      }

      if (m_backendSocket != null) {
         try {
            m_backendSocket.close();
         } catch (IOException var6) {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Unable to close backend socket: {0}", var6.toString()));
            }
         }

         m_backendSocket = null;
      }
   }

   private static String getPacketCodeName(byte code) {
      String name;
      switch (code) {
         case -124:
            name = "CHILD_LAUNCH";
            break;
         case -123:
            name = "CHILD_TERM";
            break;
         case -122:
            name = "LOGFILE";
            break;
         case -121:
            name = "CHECK_DEADLOCK";
            break;
         case -120:
            name = "DEADLOCK";
            break;
         case -119:
            name = "APPEAR_ORPHAN";
            break;
         case -118:
            name = "PAUSE";
            break;
         case -117:
            name = "RESUME";
            break;
         case -116:
            name = "GC";
            break;
         case -115:
            name = "FIRE_USER_EVENT";
            break;
         case -114:
            name = "SECOND_INVOCATION_EVENT";
            break;
         case -113:
            name = "FIRE_CTRL_EVENT";
            break;
         case -112:
            name = "SUSPEND_TIMEOUTS";
            break;
         case -111:
            name = "RESUME_TIMEOUTS";
            break;
         case 100:
            name = "START";
            break;
         case 101:
            name = "STOP";
            break;
         case 102:
            name = "RESTART";
            break;
         case 103:
            name = "PING";
            break;
         case 104:
            name = "STOP_PENDING";
            break;
         case 105:
            name = "START_PENDING";
            break;
         case 106:
            name = "STARTED";
            break;
         case 107:
            name = "STOPPED";
            break;
         case 108:
            name = "JAVA_PID";
            break;
         case 110:
            name = "KEY";
            break;
         case 111:
            name = "BADKEY";
            break;
         case 112:
            name = "LOW_LOG_LEVEL";
            break;
         case 113:
            name = "PING_TIMEOUT";
            break;
         case 114:
            name = "SERVICE_CONTROL_CODE";
            break;
         case 115:
            name = "PROPERTIES";
            break;
         case 117:
            name = "LOG(DEBUG)";
            break;
         case 118:
            name = "LOG(INFO)";
            break;
         case 119:
            name = "LOG(STATUS)";
            break;
         case 120:
            name = "LOG(WARN)";
            break;
         case 121:
            name = "LOG(ERROR)";
            break;
         case 122:
            name = "LOG(FATAL)";
            break;
         case 123:
            name = "LOG(ADVICE)";
            break;
         case 124:
            name = "LOG(NOTICE)";
            break;
         default:
            name = "UNKNOWN(" + code + ")";
      }

      return name;
   }

   private static synchronized void sendCommand(byte code, String message) {
      if (m_debug && (code != 103 || !message.startsWith("silent"))) {
         if (!m_backendConnected) {
            m_outDebug.println(getRes().getString("Backend not connected, not sending packet {0} : {1}", getPacketCodeName(code), message));
            if (code == 101) {
               m_pendingStopMessage = message;
            }
         } else {
            m_outDebug.println(getRes().getString("Send a packet {0} : {1}", getPacketCodeName(code), message));
         }
      }

      boolean sentCommand = false;
      if (!m_appearHung) {
         if (code == 105 || code == 106) {
            m_lastPingTicks = getTicks();
         }

         if (m_backendConnected) {
            try {
               byte[] messageBytes = message.getBytes();
               if (m_commandBuffer.length < messageBytes.length + 2) {
                  m_commandBuffer = new byte[messageBytes.length + 2];
               }

               m_commandBuffer[0] = code;
               System.arraycopy(messageBytes, 0, m_commandBuffer, 1, messageBytes.length);
               int len = messageBytes.length + 2;
               m_commandBuffer[len - 1] = 0;
               m_backendOS.write(m_commandBuffer, 0, len);
               m_backendOS.flush();
               sentCommand = true;
            } catch (IOException var5) {
               m_outError.println(var5);
               var5.printStackTrace(m_outError);
               closeBackend();
            }
         }
      }

      if (!sentCommand) {
         switch (code) {
            case -124:
               m_outError.println(
                  getRes()
                     .getString(
                        "Failed to notify the Wrapper process that child with PID={0} was launched.  The Wrapper will not be able to make sure it is terminated when the Java process exits.",
                        message
                     )
               );
               break;
            case -123:
               if (m_debug) {
                  m_outDebug.println(
                     getRes()
                        .getString("Failed to notify the Wrapper process that child with PID={0} completed.  The Wrapper will recover on its own.", message)
                  );
               }
         }
      }
   }

   private static void handleBackend() {
      WrapperPingEvent pingEvent = new WrapperPingEvent();
      PrintStream out_prev = m_out;
      PrintStream err_prev = m_err;

      try {
         if (m_debug) {
            m_outDebug.println(getRes().getString("handleBackend()"));
         }

         DataInputStream is = new DataInputStream(m_backendIS);

         while (!m_disposed) {
            try {
               if (m_debug) {
                  if (out_prev != System.out) {
                     m_outDebug.println(
                        getRes()
                           .getString(
                              "WARNING - {0} has been reassigned by the Java Application to an instance of {1}\n          Depending on the implementation of {1}, log output to {0} may no longer be redirected to the Wrapper log or console.",
                              "STDOUT",
                              System.out.getClass().getName()
                           )
                     );
                     out_prev = System.out;
                  }

                  if (err_prev != System.err) {
                     m_outDebug.println(
                        getRes()
                           .getString(
                              "WARNING - {0} has been reassigned by the Java Application to an instance of {1}\n          Depending on the implementation of {1}, log output to {0} may no longer be redirected to the Wrapper log or console.",
                              "STDERR",
                              System.err.getClass().getName()
                           )
                     );
                     err_prev = System.err;
                  }
               }

               byte code = is.readByte();
               int i = 0;

               byte b;
               do {
                  b = is.readByte();
                  if (b != 0) {
                     if (i >= m_backendReadBuffer.length) {
                        byte[] tmp = m_backendReadBuffer;
                        m_backendReadBuffer = new byte[tmp.length + 256];
                        System.arraycopy(tmp, 0, m_backendReadBuffer, 0, tmp.length);
                     }

                     m_backendReadBuffer[i] = b;
                     i++;
                  }
               } while (b != 0);

               String msg;
               if (!isZOS()) {
                  msg = new String(m_backendReadBuffer, 0, i, "UTF-8");
               } else {
                  msg = new String(m_backendReadBuffer, 0, i);
               }

               if (!m_appearHung) {
                  if (m_debug) {
                     String logMsg;
                     if (code == 115) {
                        logMsg = getRes().getString("(Property Values, Size={0})", Integer.toString(i));
                     } else {
                        logMsg = msg;
                     }

                     if (code != 103 || !msg.startsWith("silent")) {
                        m_outDebug.println(getRes().getString("Received a packet {0} : {1}", getPacketCodeName(code), logMsg));
                     }
                  }

                  if (m_slowSeconds > 0) {
                     if (m_debug) {
                        m_outDebug.println(getRes().getString("  Delay packet processing by {0} seconds.", new Integer(m_slowSeconds)));
                     }

                     try {
                        Thread.sleep(m_slowSeconds * 1000);
                     } catch (InterruptedException var16) {
                     }
                  }

                  switch (code) {
                     case -122:
                        m_logFile = new File(msg);
                        WrapperLogFileChangedEvent event = new WrapperLogFileChangedEvent(m_logFile);
                        fireWrapperEvent(event);
                        break;
                     case -121:
                        boolean deadLocked = checkDeadlocks();
                        if (deadLocked) {
                           sendCommand((byte)-120, "deadLock");
                        }
                        break;
                     case -118:
                        try {
                           int actionSourceCode = Integer.parseInt(msg);
                           if (m_debug) {
                              m_outDebug.println(
                                 getRes().getString("Pause from Wrapper with action source: {0}", WrapperServicePauseEvent.getSourceCodeName(actionSourceCode))
                              );
                           }

                           WrapperServicePauseEvent eventx = new WrapperServicePauseEvent(actionSourceCode);
                           fireWrapperEvent(eventx);
                        } catch (NumberFormatException var13) {
                           m_outError.println(getRes().getString("Encountered an Illegal action source code from the Wrapper: {0}", msg));
                        }
                        break;
                     case -117:
                        try {
                           int actionSourceCode = Integer.parseInt(msg);
                           if (m_debug) {
                              m_outDebug.println(
                                 getRes()
                                    .getString("Resume from Wrapper with action source: {0}", WrapperServiceResumeEvent.getSourceCodeName(actionSourceCode))
                              );
                           }

                           WrapperServiceResumeEvent eventx = new WrapperServiceResumeEvent(actionSourceCode);
                           fireWrapperEvent(eventx);
                        } catch (NumberFormatException var12) {
                           m_outError.println(getRes().getString("Encountered an Illegal action source code from the Wrapper: {0}", msg));
                        }
                        break;
                     case -116:
                        try {
                           int actionSourceCode = Integer.parseInt(msg);
                           if (m_debug) {
                              m_outDebug.println(
                                 getRes()
                                    .getString(
                                       "Garbage Collection request from Wrapper with action source: {0}",
                                       WrapperServiceActionEvent.getSourceCodeName(actionSourceCode)
                                    )
                              );
                           }

                           System.gc();
                        } catch (NumberFormatException var11) {
                           m_outError.println(getRes().getString("Encountered an Illegal action source code from the Wrapper: {0}", msg));
                        }
                        break;
                     case -114:
                        WrapperSecondInvocationEvent secondInvocationEvent = new WrapperSecondInvocationEvent();
                        fireWrapperEvent(secondInvocationEvent);
                        sendCommand((byte)-114, "");
                        break;
                     case -113:
                        if (m_listener != null) {
                           if (msg.equals("WRAPPER_CTRL_LOGOFF_EVENT")) {
                              controlEvent(202);
                           } else if (msg.equals("WRAPPER_CTRL_SHUTDOWN_EVENT")) {
                              controlEvent(203);
                           }
                        }
                        break;
                     case 100:
                        if (m_stoppingInit) {
                           if (m_debug) {
                              m_outDebug.println(getRes().getString("Java stop initiated.  Skipping application startup."));
                           }
                        } else {
                           startInner(false);
                        }
                        break;
                     case 101:
                        if (m_stopping) {
                           if (m_debug) {
                              m_outDebug.println(getRes().getString("Already stopping"));
                           }
                        } else {
                           privilegedStopInner(0);
                        }
                        break;
                     case 103:
                        m_lastPingTicks = getTicks();
                        sendCommand((byte)103, msg);
                        if (m_produceCoreEvents) {
                           fireWrapperEvent(pingEvent);
                        }
                        break;
                     case 111:
                        m_outError.println(getRes().getString("Authorization key rejected by Wrapper."));
                        m_outError.println(getRes().getString("Exiting JVM..."));
                        closeBackend();
                        privilegedStopInner(1);
                        break;
                     case 112:
                        try {
                           m_lowLogLevel = Integer.parseInt(msg);
                           m_debug = m_lowLogLevel <= 1;
                           if (m_debug) {
                              m_outDebug.println(getRes().getString("LowLogLevel from Wrapper is {0}", new Integer(m_lowLogLevel)));
                           }
                        } catch (NumberFormatException var15) {
                           m_outError.println(getRes().getString("Encountered an Illegal LowLogLevel from the Wrapper: {0}", msg));
                        }
                     case 113:
                        break;
                     case 114:
                        try {
                           int serviceControlCode = Integer.parseInt(msg);
                           if (m_debug) {
                              m_outDebug.println(getRes().getString("ServiceControlCode from Wrapper with code {0}", new Integer(serviceControlCode)));
                           }

                           WrapperServiceControlEvent eventx = new WrapperServiceControlEvent(serviceControlCode);
                           fireWrapperEvent(eventx);
                        } catch (NumberFormatException var14) {
                           m_outError.println(getRes().getString("Encountered an Illegal ServiceControlCode from the Wrapper: {0}", msg));
                        }
                        break;
                     case 115:
                        readProperties(msg);
                        nativeLoadWrapperProperties();
                        break;
                     default:
                        m_outInfo.println(getRes().getString("Wrapper code received an unknown packet type: {0}", new Integer(code)));
                  }
               }
            } catch (SocketTimeoutException var17) {
               if (m_debug) {
                  m_outDebug.println(
                     getRes().getString("Backend socket timed out.  Attempting to continue.  (SO_TIMEOUT={0}ms.)", new Integer(m_backendSocket.getSoTimeout()))
                  );
               }
            }
         }

         if (m_debug) {
            m_outDebug.println(getRes().getString("Backend handler loop completed.  Disposed: {0}", m_disposed ? "True" : "False"));
         }
      } catch (SocketException var18) {
         if (m_debug) {
            if (m_backendSocket == null) {
               m_outDebug.println(getRes().getString("Closed backend socket (Normal): {0}", var18));
            } else {
               m_outDebug.println(getRes().getString("Closed backend socket: {0}", var18));
            }
         }
      } catch (IOException var19) {
         if (m_debug) {
            m_outDebug.println(getRes().getString("Closed backend: {0}", var19));
         }
      }
   }

   private static void startRunner() {
      if (isControlledByNativeWrapper()) {
         if (m_commRunner == null) {
            m_commRunner = new Thread(m_instance, "Wrapper-Connection");
            m_commRunner.setDaemon(true);
            m_commRunner.start();
         }

         synchronized (WrapperManager.class) {
            while (!m_commRunnerStarted) {
               try {
                  WrapperManager.class.wait(100L);
               } catch (InterruptedException var5) {
               }
            }
         }
      } else {
         synchronized (WrapperManager.class) {
            m_commRunnerStarted = true;
            WrapperManager.class.notifyAll();
         }
      }
   }

   public void run() {
      if (Thread.currentThread() != m_commRunner) {
         throw new IllegalStateException(getRes().getString("Only the communications runner thread is allowed to call this method."));
      } else {
         if (m_debug) {
            m_outDebug.println(getRes().getString("Communications runner thread started."));
         }

         Thread.currentThread().setPriority(10);
         m_lastPingTicks = getTicks();
         boolean forceShutdown = false;

         try {
            openBackend();
            if (!m_commRunnerStarted) {
               synchronized (WrapperManager.class) {
                  m_commRunnerStarted = true;
                  WrapperManager.class.notifyAll();
               }
            }

            verifyWrapperVersion();
            if (m_libraryLoaded) {
               verifyNativeLibraryVersion();
            }

            if (m_wrapperVersionOk && m_libraryVersionOk && m_libraryLoaded) {
               sendCommand((byte)108, Integer.toString(getJavaPID()));
            } else {
               forceShutdown = true;
               stop(1);
            }

            if (m_backendSocket == null && !m_backendConnected) {
               try {
                  Thread.sleep(100L);
               } catch (InterruptedException var13) {
               }
            } else {
               handleBackend();
            }
         } catch (ThreadDeath var16) {
            m_outError.println(getRes().getString("Server daemon killed"));
         } catch (Throwable var17) {
            if (!isShuttingDown()) {
               m_outError.println(getRes().getString("Server daemon died!"));
               var17.printStackTrace(m_outError);
            } else if (m_debug) {
               m_outDebug.println(getRes().getString("Server daemon died!"));
               var17.printStackTrace(m_outDebug);
            }
         } finally {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Returned from backend handler."));
            }

            if (forceShutdown) {
               safeSystemExit(1);
            } else {
               closeBackend();
               if (!isShuttingDown()) {
                  if (m_detachStarted && m_started) {
                     m_outInfo.println(getRes().getString("The backend was closed as expected."));
                     if (isNativeLibraryOk()) {
                        nativeRedirectPipes();
                     } else {
                        m_outError.println(
                           getRes()
                              .getString(
                                 "Failed to redirect stdout and stderr before the Wrapper exits.\nOutput from the JVM may block.\nPlease make sure the native library has been properly initialized."
                              )
                        );
                     }
                  } else {
                     m_outError.println(getRes().getString("The backend was closed unexpectedly.  Restart to resync with the Wrapper."));
                     restart();
                  }
               }
            }
         }

         synchronized (WrapperManager.class) {
            if (!m_commRunnerStarted) {
               m_commRunnerStarted = true;
               WrapperManager.class.notifyAll();
            }
         }

         if (m_debug) {
            m_outDebug.println(getRes().getString("Server daemon shut down"));
         }
      }
   }

   private static boolean checkDeadlocks() throws WrapperLicenseError {
      if (isStandardEdition()) {
         boolean result = false;
         if (isNativeLibraryOk()) {
            result = nativeCheckDeadLocks();
         } else {
            if (m_debug) {
               m_outDebug.println(getRes().getString("Deadlock check skipped.  Native call unavailable."));
            }

            result = false;
         }

         return result;
      } else {
         return false;
      }
   }

   // $VF: synthetic method
   static void access$000() {
      privilegedClassInit();
   }

   // $VF: synthetic method
   static boolean access$102(boolean x0) {
      m_hookTriggered = x0;
      return x0;
   }

   // $VF: synthetic method
   static boolean access$200() {
      return m_debug;
   }

   // $VF: synthetic method
   static WrapperPrintStream access$300() {
      return m_outDebug;
   }

   // $VF: synthetic method
   static Thread access$402(Thread x0) {
      m_startupRunner = x0;
      return x0;
   }

   // $VF: synthetic method
   static boolean access$502(boolean x0) {
      m_stopped = x0;
      return x0;
   }

   // $VF: synthetic method
   static boolean access$500() {
      return m_stopped;
   }

   // $VF: synthetic method
   static boolean access$800() {
      return m_useSystemTime;
   }

   // $VF: synthetic method
   static int access$900() {
      return getSystemTicks();
   }

   // $VF: synthetic method
   static int access$1008() {
      return m_ticks++;
   }

   // $VF: synthetic method
   static int access$1000() {
      return m_ticks;
   }

   // $VF: synthetic method
   static int access$1100() {
      return m_timerSlowThreshold;
   }

   // $VF: synthetic method
   static int access$1300() {
      return m_timerFastThreshold;
   }

   // $VF: synthetic method
   static int access$1400() {
      return getTicks();
   }

   // $VF: synthetic method
   static int access$1500() {
      return m_eventRunnerTicks;
   }

   // $VF: synthetic method
   static long access$1600(int x0, int x1) {
      return getTickAge(x0, x1);
   }

   // $VF: synthetic method
   static long access$1700() {
      return m_cpuTimeout;
   }

   // $VF: synthetic method
   static int access$1802(int x0) {
      m_lastPingTicks = x0;
      return x0;
   }

   // $VF: synthetic method
   static int access$1502(int x0) {
      m_eventRunnerTicks = x0;
      return x0;
   }

   // $VF: synthetic method
   static boolean access$1900() {
      return m_produceCoreEvents;
   }

   // $VF: synthetic method
   static void access$2200(WrapperEvent x0) {
      fireWrapperEvent(x0);
   }

   // $VF: synthetic method
   static int access$2300() {
      return nativeGetControlEvent();
   }

   // $VF: synthetic method
   static void access$2400(int x0) {
      controlEvent(x0);
   }

   // $VF: synthetic method
   static Thread access$400() {
      return m_startupRunner;
   }

   // $VF: synthetic method
   static void access$2500(WrapperListener x0, String[] x1) {
      privilegedStart(x0, x1);
   }

   // $VF: synthetic method
   static void access$2800() {
      restartInner();
   }

   // $VF: synthetic method
   static void access$2900(int x0) {
      privilegedStopInner(x0);
   }

   // $VF: synthetic method
   static void access$3000(int x0, int x1) {
      stopCommon(x0, x1);
   }

   // $VF: synthetic method
   static String[] access$3500() {
      return m_args;
   }

   // $VF: synthetic method
   static WrapperListener access$3600() {
      return m_listener;
   }

   // $VF: synthetic method
   static WrapperPrintStream access$3700() {
      return m_outError;
   }

   // $VF: synthetic method
   static void access$3800() {
      startCompleted();
   }

   static {
      AccessController.doPrivileged(new WrapperManager$1());
   }

   private static class ShutdownLock {
      private final Thread m_thread;
      private int m_count;

      private ShutdownLock(Thread thread) {
         this.m_thread = thread;
      }

      // $VF: synthetic method
      ShutdownLock(Thread x0, WrapperManager$1 x1) {
         this(x0);
      }
   }

   private static class WrapperEventListenerMask {
      private WrapperEventListener m_listener;
      private long m_mask;

      private WrapperEventListenerMask() {
      }

      // $VF: synthetic method
      WrapperEventListenerMask(WrapperManager$1 x0) {
         this();
      }
   }

   private static class WrapperInputStream extends InputStream {
      private WrapperInputStream() {
      }

      public int read() throws IOException {
         WrapperManager.m_outInfo
            .println(
               WrapperManager.getRes()
                  .getString("WARNING - System.in has been disabled by the wrapper.disable_console_input property.  Calls will block indefinitely.")
            );

         while (true) {
            synchronized (this) {
               try {
                  this.wait();
               } catch (InterruptedException var4) {
               }
            }
         }
      }

      // $VF: synthetic method
      WrapperInputStream(WrapperManager$1 x0) {
         this();
      }
   }

   private static class WrapperTickEventImpl extends WrapperTickEvent {
      private int m_ticks;
      private int m_tickOffset;

      private WrapperTickEventImpl() {
      }

      public int getTicks() {
         return this.m_ticks;
      }

      public int getTickOffset() {
         return this.m_tickOffset;
      }

      // $VF: synthetic method
      WrapperTickEventImpl(WrapperManager$1 x0) {
         this();
      }

      // $VF: synthetic method
      static int access$2002(WrapperManager.WrapperTickEventImpl x0, int x1) {
         return x0.m_ticks = x1;
      }

      // $VF: synthetic method
      static int access$2102(WrapperManager.WrapperTickEventImpl x0, int x1) {
         return x0.m_tickOffset = x1;
      }
   }
}
