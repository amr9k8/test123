package javax.activation;

public abstract class CommandMap {
   private static CommandMap defaultCommandMap = null;
   // $VF: synthetic field
   static Class class$javax$activation$CommandMap;

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }

   public abstract DataContentHandler createDataContentHandler(String var1);

   public abstract CommandInfo[] getAllCommands(String var1);

   public abstract CommandInfo getCommand(String var1, String var2);

   public static CommandMap getDefaultCommandMap() {
      if (defaultCommandMap == null) {
         defaultCommandMap = new MailcapCommandMap();
      }

      return defaultCommandMap;
   }

   public abstract CommandInfo[] getPreferredCommands(String var1);

   public static void setDefaultCommandMap(CommandMap var0) {
      SecurityManager var1 = System.getSecurityManager();
      if (var1 != null) {
         try {
            var1.checkSetFactory();
         } catch (SecurityException var3) {
            if ((class$javax$activation$CommandMap != null
                     ? class$javax$activation$CommandMap
                     : (class$javax$activation$CommandMap = class$("javax.activation.CommandMap")))
                  .getClassLoader()
               != var0.getClass().getClassLoader()) {
               throw var3;
            }
         }
      }

      defaultCommandMap = var0;
   }
}
