package com.adventnet.rss.reader;

import com.adventnet.rss.impl.IdGenerator;
import java.util.Collection;

public class FeedLoginParams {
   long feedLoginId;
   int port = 80;
   String productName;
   String host;
   String userName;
   String password;
   String labelPass;
   String labelUser;
   String labelPassVal;
   String labelUserVal;
   String actionClass;
   String protocol;
   String loginUrl;
   String contextPath = "";
   Collection feedUrlObj;
   FeedProxyParams proxyDetails;
   long proxyid;

   public FeedLoginParams() {
      this.feedLoginId = IdGenerator.getInstance().getId();
   }

   public long getFeedLoginId() {
      return this.feedLoginId;
   }

   public void setFeedLoginID(long feedLoginId) {
      this.feedLoginId = feedLoginId;
   }

   public String getProtocol() {
      return this.protocol;
   }

   public void setProtocol(String protocol) {
      this.protocol = protocol;
   }

   public String getRemoteHost() {
      return this.host;
   }

   public void setRemoteHost(String host) {
      this.host = host;
   }

   public int getRemotePort() {
      return this.port;
   }

   public void setRemotePort(int port) {
      this.port = port;
   }

   public String getUserName() {
      return this.userName;
   }

   public void setUserName(String userName) {
      this.userName = userName;
   }

   public String getPassword() {
      return this.password;
   }

   public void setPassword(String password) {
      this.password = password;
   }

   public String getLabelUser() {
      return this.labelUser;
   }

   public void setLabelUser(String labelUser) {
      this.labelUser = labelUser;
   }

   public String getLabelPass() {
      return this.labelPass;
   }

   public void setLabelPass(String labelPass) {
      this.labelPass = labelPass;
   }

   public String getLabelUserVal() {
      return this.labelUserVal;
   }

   public void setLabelUserVal(String labelUserVal) {
      this.labelUserVal = labelUserVal;
   }

   public String getLabelPassVal() {
      return this.labelPassVal;
   }

   public void setLabelPassVal(String labelPassVal) {
      this.labelPassVal = labelPassVal;
   }

   public void setActionClass(String actionClass) {
      this.actionClass = actionClass;
   }

   public String getActionClass() {
      return this.actionClass;
   }

   public void setLoginUrl(String loginUrl) {
      this.loginUrl = loginUrl;
   }

   public String getLoginUrl() {
      return this.loginUrl;
   }

   public Collection getFeedURLObjects() {
      return this.feedUrlObj;
   }

   public void setFeedURLObjects(Collection feedUrlObj) {
      this.feedUrlObj = feedUrlObj;
   }

   public void setProxyID(long proxyid) {
      this.proxyid = proxyid;
   }

   public long getProxyID() {
      return this.proxyid;
   }

   public FeedProxyParams getFeedProxyParams() {
      return this.proxyDetails;
   }

   public void setFeedProxyParams(FeedProxyParams proxyDetails) {
      this.proxyDetails = proxyDetails;
   }

   public String getProductName() {
      return this.productName;
   }

   public void setProductName(String productName) {
      this.productName = productName;
   }

   public String getContextPath() {
      return this.contextPath;
   }

   public void setContextPath(String contextPath) {
      this.contextPath = contextPath;
   }
}
