package com.manageengine.ads.fw.websocket;

import com.manageengine.ads.fw.authentication.AuthObject;
import javax.servlet.http.HttpSession;
import javax.websocket.HandshakeResponse;
import javax.websocket.server.HandshakeRequest;
import javax.websocket.server.ServerEndpointConfig;
import javax.websocket.server.ServerEndpointConfig.Configurator;

public class WebsockeHttpSessionConfigurator extends Configurator implements WebSocketConstants {
   public void modifyHandshake(ServerEndpointConfig config, HandshakeRequest request, HandshakeResponse response) {
      HttpSession httpSession = (HttpSession)request.getHttpSession();
      if (null != httpSession) {
         AuthObject authObject = (AuthObject)httpSession.getAttribute("AUTH_OBJECT");
         Long userID = authObject.getUserId();
         config.getUserProperties().put("USER_ID", userID);
         config.getUserProperties().put("HTTP_SESSION", httpSession);
      }
   }
}
