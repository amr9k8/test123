package javax.websocket;

public interface MessageHandler {
   public interface Partial<T> extends MessageHandler {
      void onMessage(T var1, boolean var2);
   }

   public interface Whole<T> extends MessageHandler {
      void onMessage(T var1);
   }
}
