package javax.websocket;

import java.util.Iterator;
import java.util.ServiceLoader;

public abstract class ContainerProvider {
   private static final String DEFAULT_PROVIDER_CLASS_NAME = "org.apache.tomcat.websocket.WsWebSocketContainer";

   public static WebSocketContainer getWebSocketContainer() {
      WebSocketContainer result = null;
      ServiceLoader<ContainerProvider> serviceLoader = ServiceLoader.load(ContainerProvider.class);
      Iterator<ContainerProvider> iter = serviceLoader.iterator();

      while (result == null && iter.hasNext()) {
         result = iter.next().getContainer();
      }

      if (result == null) {
         try {
            Class<WebSocketContainer> clazz = (Class<WebSocketContainer>)Class.forName("org.apache.tomcat.websocket.WsWebSocketContainer");
            result = clazz.getConstructor().newInstance();
         } catch (IllegalArgumentException | SecurityException | ReflectiveOperationException var4) {
         }
      }

      return result;
   }

   protected abstract WebSocketContainer getContainer();
}
