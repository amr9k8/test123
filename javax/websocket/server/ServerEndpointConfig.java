package javax.websocket.server;

import java.security.AccessController;
import java.security.PrivilegedAction;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.ServiceLoader;
import javax.websocket.Decoder;
import javax.websocket.Encoder;
import javax.websocket.EndpointConfig;
import javax.websocket.Extension;
import javax.websocket.HandshakeResponse;

public interface ServerEndpointConfig extends EndpointConfig {
   Class<?> getEndpointClass();

   String getPath();

   List<String> getSubprotocols();

   List<Extension> getExtensions();

   ServerEndpointConfig.Configurator getConfigurator();

   public static final class Builder {
      private final Class<?> endpointClass;
      private final String path;
      private List<Class<? extends Encoder>> encoders = Collections.emptyList();
      private List<Class<? extends Decoder>> decoders = Collections.emptyList();
      private List<String> subprotocols = Collections.emptyList();
      private List<Extension> extensions = Collections.emptyList();
      private ServerEndpointConfig.Configurator configurator = ServerEndpointConfig.Configurator.fetchContainerDefaultConfigurator();

      public static ServerEndpointConfig.Builder create(Class<?> endpointClass, String path) {
         return new ServerEndpointConfig.Builder(endpointClass, path);
      }

      private Builder(Class<?> endpointClass, String path) {
         if (endpointClass == null) {
            throw new IllegalArgumentException("Endpoint class may not be null");
         } else if (path == null) {
            throw new IllegalArgumentException("Path may not be null");
         } else if (path.isEmpty()) {
            throw new IllegalArgumentException("Path may not be empty");
         } else if (path.charAt(0) != '/') {
            throw new IllegalArgumentException("Path must start with '/'");
         } else {
            this.endpointClass = endpointClass;
            this.path = path;
         }
      }

      public ServerEndpointConfig build() {
         return new DefaultServerEndpointConfig(
            this.endpointClass, this.path, this.subprotocols, this.extensions, this.encoders, this.decoders, this.configurator
         );
      }

      public ServerEndpointConfig.Builder encoders(List<Class<? extends Encoder>> encoders) {
         if (encoders != null && encoders.size() != 0) {
            this.encoders = Collections.unmodifiableList(encoders);
         } else {
            this.encoders = Collections.emptyList();
         }

         return this;
      }

      public ServerEndpointConfig.Builder decoders(List<Class<? extends Decoder>> decoders) {
         if (decoders != null && decoders.size() != 0) {
            this.decoders = Collections.unmodifiableList(decoders);
         } else {
            this.decoders = Collections.emptyList();
         }

         return this;
      }

      public ServerEndpointConfig.Builder subprotocols(List<String> subprotocols) {
         if (subprotocols != null && subprotocols.size() != 0) {
            this.subprotocols = Collections.unmodifiableList(subprotocols);
         } else {
            this.subprotocols = Collections.emptyList();
         }

         return this;
      }

      public ServerEndpointConfig.Builder extensions(List<Extension> extensions) {
         if (extensions != null && extensions.size() != 0) {
            this.extensions = Collections.unmodifiableList(extensions);
         } else {
            this.extensions = Collections.emptyList();
         }

         return this;
      }

      public ServerEndpointConfig.Builder configurator(ServerEndpointConfig.Configurator serverEndpointConfigurator) {
         if (serverEndpointConfigurator == null) {
            this.configurator = ServerEndpointConfig.Configurator.fetchContainerDefaultConfigurator();
         } else {
            this.configurator = serverEndpointConfigurator;
         }

         return this;
      }
   }

   public static class Configurator {
      private static volatile ServerEndpointConfig.Configurator defaultImpl = null;
      private static final Object defaultImplLock = new Object();
      private static final String DEFAULT_IMPL_CLASSNAME = "org.apache.tomcat.websocket.server.DefaultServerEndpointConfigurator";

      static ServerEndpointConfig.Configurator fetchContainerDefaultConfigurator() {
         if (defaultImpl == null) {
            synchronized (defaultImplLock) {
               if (defaultImpl == null) {
                  if (System.getSecurityManager() == null) {
                     defaultImpl = loadDefault();
                  } else {
                     defaultImpl = AccessController.doPrivileged(new ServerEndpointConfig.Configurator.PrivilegedLoadDefault());
                  }
               }
            }
         }

         return defaultImpl;
      }

      private static ServerEndpointConfig.Configurator loadDefault() {
         ServerEndpointConfig.Configurator result = null;
         ServiceLoader<ServerEndpointConfig.Configurator> serviceLoader = ServiceLoader.load(ServerEndpointConfig.Configurator.class);
         Iterator<ServerEndpointConfig.Configurator> iter = serviceLoader.iterator();

         while (result == null && iter.hasNext()) {
            result = iter.next();
         }

         if (result == null) {
            try {
               Class<ServerEndpointConfig.Configurator> clazz = (Class<ServerEndpointConfig.Configurator>)Class.forName(
                  "org.apache.tomcat.websocket.server.DefaultServerEndpointConfigurator"
               );
               result = clazz.getConstructor().newInstance();
            } catch (IllegalArgumentException | SecurityException | ReflectiveOperationException var4) {
            }
         }

         return result;
      }

      public String getNegotiatedSubprotocol(List<String> supported, List<String> requested) {
         return fetchContainerDefaultConfigurator().getNegotiatedSubprotocol(supported, requested);
      }

      public List<Extension> getNegotiatedExtensions(List<Extension> installed, List<Extension> requested) {
         return fetchContainerDefaultConfigurator().getNegotiatedExtensions(installed, requested);
      }

      public boolean checkOrigin(String originHeaderValue) {
         return fetchContainerDefaultConfigurator().checkOrigin(originHeaderValue);
      }

      public void modifyHandshake(ServerEndpointConfig sec, HandshakeRequest request, HandshakeResponse response) {
         fetchContainerDefaultConfigurator().modifyHandshake(sec, request, response);
      }

      public <T> T getEndpointInstance(Class<T> clazz) throws InstantiationException {
         return fetchContainerDefaultConfigurator().getEndpointInstance(clazz);
      }

      private static class PrivilegedLoadDefault implements PrivilegedAction<ServerEndpointConfig.Configurator> {
         private PrivilegedLoadDefault() {
         }

         public ServerEndpointConfig.Configurator run() {
            return ServerEndpointConfig.Configurator.loadDefault();
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         public Object run() {
            return this.run();
         }
      }
   }
}
