package javax.websocket;

import java.io.Closeable;
import java.io.IOException;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface Session extends Closeable {
   WebSocketContainer getContainer();

   void addMessageHandler(MessageHandler var1) throws IllegalStateException;

   Set<MessageHandler> getMessageHandlers();

   void removeMessageHandler(MessageHandler var1);

   String getProtocolVersion();

   String getNegotiatedSubprotocol();

   List<Extension> getNegotiatedExtensions();

   boolean isSecure();

   boolean isOpen();

   long getMaxIdleTimeout();

   void setMaxIdleTimeout(long var1);

   void setMaxBinaryMessageBufferSize(int var1);

   int getMaxBinaryMessageBufferSize();

   void setMaxTextMessageBufferSize(int var1);

   int getMaxTextMessageBufferSize();

   RemoteEndpoint.Async getAsyncRemote();

   RemoteEndpoint.Basic getBasicRemote();

   String getId();

   @Override
   void close() throws IOException;

   void close(CloseReason var1) throws IOException;

   URI getRequestURI();

   Map<String, List<String>> getRequestParameterMap();

   String getQueryString();

   Map<String, String> getPathParameters();

   Map<String, Object> getUserProperties();

   Principal getUserPrincipal();

   Set<Session> getOpenSessions();

   <T> void addMessageHandler(Class<T> var1, MessageHandler.Partial<T> var2) throws IllegalStateException;

   <T> void addMessageHandler(Class<T> var1, MessageHandler.Whole<T> var2) throws IllegalStateException;
}
