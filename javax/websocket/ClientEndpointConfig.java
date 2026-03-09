package javax.websocket;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public interface ClientEndpointConfig extends EndpointConfig {
   List<String> getPreferredSubprotocols();

   List<Extension> getExtensions();

   ClientEndpointConfig.Configurator getConfigurator();

   public static final class Builder {
      private static final ClientEndpointConfig.Configurator DEFAULT_CONFIGURATOR = new ClientEndpointConfig.Configurator() {};
      private ClientEndpointConfig.Configurator configurator = DEFAULT_CONFIGURATOR;
      private List<String> preferredSubprotocols = Collections.emptyList();
      private List<Extension> extensions = Collections.emptyList();
      private List<Class<? extends Encoder>> encoders = Collections.emptyList();
      private List<Class<? extends Decoder>> decoders = Collections.emptyList();

      public static ClientEndpointConfig.Builder create() {
         return new ClientEndpointConfig.Builder();
      }

      private Builder() {
      }

      public ClientEndpointConfig build() {
         return new DefaultClientEndpointConfig(this.preferredSubprotocols, this.extensions, this.encoders, this.decoders, this.configurator);
      }

      public ClientEndpointConfig.Builder configurator(ClientEndpointConfig.Configurator configurator) {
         if (configurator == null) {
            this.configurator = DEFAULT_CONFIGURATOR;
         } else {
            this.configurator = configurator;
         }

         return this;
      }

      public ClientEndpointConfig.Builder preferredSubprotocols(List<String> preferredSubprotocols) {
         if (preferredSubprotocols != null && preferredSubprotocols.size() != 0) {
            this.preferredSubprotocols = Collections.unmodifiableList(preferredSubprotocols);
         } else {
            this.preferredSubprotocols = Collections.emptyList();
         }

         return this;
      }

      public ClientEndpointConfig.Builder extensions(List<Extension> extensions) {
         if (extensions != null && extensions.size() != 0) {
            this.extensions = Collections.unmodifiableList(extensions);
         } else {
            this.extensions = Collections.emptyList();
         }

         return this;
      }

      public ClientEndpointConfig.Builder encoders(List<Class<? extends Encoder>> encoders) {
         if (encoders != null && encoders.size() != 0) {
            this.encoders = Collections.unmodifiableList(encoders);
         } else {
            this.encoders = Collections.emptyList();
         }

         return this;
      }

      public ClientEndpointConfig.Builder decoders(List<Class<? extends Decoder>> decoders) {
         if (decoders != null && decoders.size() != 0) {
            this.decoders = Collections.unmodifiableList(decoders);
         } else {
            this.decoders = Collections.emptyList();
         }

         return this;
      }
   }

   public static class Configurator {
      public void beforeRequest(Map<String, List<String>> headers) {
      }

      public void afterResponse(HandshakeResponse handshakeResponse) {
      }
   }
}
