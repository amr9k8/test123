package com.adventnet.rss.reader;

import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.ParseException;
import com.adventnet.rss.core.RssParserIF;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Vector;
import org.apache.commons.httpclient.Cookie;
import org.apache.commons.httpclient.HostConfiguration;
import org.apache.commons.httpclient.HttpClient;
import org.apache.commons.httpclient.HttpException;
import org.apache.commons.httpclient.NameValuePair;
import org.apache.commons.httpclient.UsernamePasswordCredentials;
import org.apache.commons.httpclient.cookie.CookiePolicy;
import org.apache.commons.httpclient.cookie.CookieSpec;
import org.apache.commons.httpclient.methods.GetMethod;
import org.apache.commons.httpclient.methods.PostMethod;

public class RetrieveFeed {
   int port = 80;
   String host;
   String userName;
   String password;
   String labelPass;
   String labelUser;
   String labelPassVal;
   String labelUserVal;
   String actionClass;
   String loginUrl;
   String protocol = "http";
   String contextPath = "";
   String proxyPassword;
   String proxyHost;
   String proxyUserName;
   int proxyPort;
   int timeout = 5000;
   boolean isProxy = false;
   boolean logon = false;
   boolean isLogin = false;
   boolean isJdom = false;
   Hashtable table;
   FeedLoginParams loginDetails;
   FeedProxyParams proxyParams;
   FeedURL feedDetails;
   FeedObject feedObject;
   Vector feedUrlObjects;
   HttpClient client;
   GetMethod httpget = null;
   PostMethod httppost = null;

   public RetrieveFeed(FeedObject obj, boolean isJdom) {
      this.feedObject = obj;
      this.isJdom = isJdom;
      this.initialize();
   }

   public RetrieveFeed(FeedObject obj) {
      this(obj, false);
   }

   private void initialize() {
      this.loginDetails = this.feedObject.getFeedLoginParams();
      this.proxyParams = this.feedObject.getFeedProxyParams();
      if (this.proxyParams != null) {
         this.isProxy = true;
         this.proxyHost = this.proxyParams.getProxyHost();
         this.proxyPort = this.proxyParams.getProxyPort();
         this.proxyUserName = this.proxyParams.getProxyUserName();
         this.proxyPassword = this.proxyParams.getProxyPassword();
      }

      if (this.loginDetails != null) {
         this.feedUrlObjects = (Vector)this.loginDetails.getFeedURLObjects();
         this.protocol = this.loginDetails.getProtocol();
         this.host = this.loginDetails.getRemoteHost();
         this.port = this.loginDetails.getRemotePort();
         this.userName = this.loginDetails.getUserName();
         if (this.userName != null) {
            this.isLogin = true;
            this.password = this.loginDetails.getPassword();
            this.labelUser = this.loginDetails.getLabelUser();
            this.labelPass = this.loginDetails.getLabelPass();
            this.actionClass = this.loginDetails.getActionClass();
            this.loginUrl = this.loginDetails.getLoginUrl();
            this.contextPath = this.loginDetails.getContextPath();
            if (this.contextPath.equals("")) {
               this.contextPath = "/";
            }
         }
      } else {
         this.isLogin = false;
         this.feedDetails = this.feedObject.getFeedURL();
         this.feedUrlObjects = new Vector();
         this.feedUrlObjects.add(this.feedDetails);
      }
   }

   private InputStream getUrlContent(FeedURL feedurl) throws IOException {
      InputStream responseBody = null;

      try {
         String feedUrl = feedurl.getFeedUrl();
         if (feedUrl != null) {
            this.httpget = new GetMethod(feedUrl);
            this.httpget.setFollowRedirects(true);
            this.httpget.setDoAuthentication(true);
            this.client.executeMethod(this.httpget);
            return this.httpget.getResponseBodyAsStream();
         }
      } catch (Exception var4) {
         System.out.println("Exception occured while getting the RSS from remote server.");
         if (var4 instanceof IOException) {
            throw new IOException(var4.getMessage());
         }
      }

      return responseBody;
   }

   public void initializeConnections() throws IOException, HttpException {
      try {
         int statuscode = -1;
         this.client = new HttpClient();
         this.client.getHostConfiguration().setHost(this.host, this.port, this.protocol);
         this.client.getState().setCookiePolicy(0);
         this.client.setTimeout(this.timeout);
         if (this.isProxy) {
            HostConfiguration hostConf = this.client.getHostConfiguration();
            hostConf.setProxy(this.proxyHost, this.proxyPort);
            this.client.setHostConfiguration(hostConf);
            UsernamePasswordCredentials cred = new UsernamePasswordCredentials(this.proxyUserName, this.proxyPassword);
            this.client.getState().setProxyCredentials(null, this.proxyHost, cred);
         }

         if (this.isLogin) {
            PostMethod authpost = new PostMethod(this.actionClass);
            NameValuePair action = new NameValuePair("action", this.actionClass);
            NameValuePair url = new NameValuePair("url", this.loginUrl);
            NameValuePair userid = new NameValuePair(this.labelUser, this.userName);
            NameValuePair passid = new NameValuePair(this.labelPass, this.password);
            authpost.setRequestBody(new NameValuePair[]{action, url, userid, passid});
            this.client.executeMethod(authpost);
            System.out.println("Login form post: " + authpost.getStatusLine().toString());
            System.out.println(" actionClass : " + this.actionClass);
            System.out.println(" loginUrl : " + this.loginUrl);
            if (authpost.getStatusLine() != null) {
               statuscode = authpost.getStatusLine().getStatusCode();
            }

            authpost.releaseConnection();
            if (statuscode != 200 && statuscode != 400) {
               throw new HttpException("Unknown Error : The received response code is " + statuscode);
            }

            CookieSpec cookiespec = CookiePolicy.getDefaultSpec();
            Cookie[] logoncookies = this.client.getState().getCookies();
            if (logoncookies.length == 0) {
               this.logon = false;
               System.out.println("Cookie is not Available hence the session is not authenticated");
               throw new HttpException("Session is not authenticated");
            }

            this.httpget = new GetMethod(this.loginUrl);
            this.httpget.setFollowRedirects(true);
            this.httpget.setDoAuthentication(true);
            this.client.executeMethod(this.httpget);
            System.out.println("httpget: " + this.httpget.getStatusLine().toString());
            if (this.httpget.getStatusLine() != null) {
               statuscode = this.httpget.getStatusLine().getStatusCode();
            }

            this.httpget.releaseConnection();
            if (statuscode == 200 || statuscode == 400) {
               logoncookies = this.client.getState().getCookies();

               for (int i = 0; i < logoncookies.length; i++) {
                  System.out.println(logoncookies[i].getName());
                  if (logoncookies[i].getName().equals("JSESSIONIDSSO")) {
                     this.logon = true;
                     break;
                  }
               }
            }

            if (!this.logon) {
               System.out.println("After redirect JSESSIONIDSSO Cookie is not Available hence the session is not authenticated");
               throw new HttpException("Session is not authenticated");
            }
         }
      } catch (Exception var10) {
         if (var10 instanceof HttpException) {
            throw new HttpException(var10.getMessage());
         }

         if (var10 instanceof IOException) {
            throw new IOException(var10.getMessage());
         }
      }
   }

   public ChannelIF getDataAndParse(FeedURL rssUrl) throws ParseException, IOException, HttpException {
      ChannelIF ch = null;
      InputStream instream = null;

      try {
         if (rssUrl != null) {
            instream = this.getUrlContent(rssUrl);
            if (instream != null) {
               if (this.isJdom) {
                  Class cl = Class.forName("com.adventnet.rss.parser.FeedParser");
                  RssParserIF parser = (RssParserIF)cl.newInstance();
                  ch = parser.parse(instream);
               } else {
                  Class cl = Class.forName("com.adventnet.rss.parser.RssParser");
                  RssParserIF parser = (RssParserIF)cl.newInstance();
                  ch = parser.parse(instream);
               }
            }
         }
      } catch (Exception var6) {
         System.out.println("Exception is occured while parsing");
         if (var6 instanceof HttpException) {
            System.out.println("Exception occured while contacting the remote server.");
            throw new HttpException(var6.getMessage());
         }

         if (var6 instanceof IOException) {
            System.out.println("Exception occured while connecting the remote server.");
            throw new IOException(var6.getMessage());
         }

         if (var6 instanceof ParseException) {
            System.out.println("Exception occured while parsing the received rss xml feed.");
            throw new ParseException(var6.getMessage());
         }
      }

      return ch;
   }

   public List getDataAndParse() throws ParseException, IOException, HttpException {
      List arrayList = new ArrayList();

      try {
         int size = this.feedUrlObjects.size();
         ChannelIF channel = null;

         for (int i = 0; i < size; i++) {
            channel = this.getDataAndParse((FeedURL)this.feedUrlObjects.get(i));
            arrayList.add(channel);
         }
      } catch (Exception var5) {
         if (var5 instanceof HttpException) {
            System.out.println("Exception occured while contacting the remote server.");
            throw new HttpException(var5.getMessage());
         }

         if (var5 instanceof IOException) {
            System.out.println("Exception occured while connecting the remote server.");
            throw new IOException(var5.getMessage());
         }

         if (var5 instanceof ParseException) {
            System.out.println("Exception occured while parsing the received rss xml feed.");
            throw new ParseException(var5.getMessage());
         }
      }

      return arrayList;
   }

   public void setTimeout(int time) {
      this.timeout = time;
   }

   public void releaseConnection() {
      if (this.httpget != null) {
         this.httpget.releaseConnection();
      }
   }
}
