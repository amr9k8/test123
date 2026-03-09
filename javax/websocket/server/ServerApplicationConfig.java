package javax.websocket.server;

import java.util.Set;
import javax.websocket.Endpoint;

public interface ServerApplicationConfig {
   Set<ServerEndpointConfig> getEndpointConfigs(Set<Class<? extends Endpoint>> var1);

   Set<Class<?>> getAnnotatedEndpointClasses(Set<Class<?>> var1);
}
