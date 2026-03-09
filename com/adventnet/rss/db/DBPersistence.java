package com.adventnet.rss.db;

import com.adventnet.rss.reader.FeedLoginParams;
import com.adventnet.rss.reader.FeedObject;
import com.adventnet.rss.reader.FeedProxyParams;
import com.adventnet.rss.reader.FeedURL;
import com.adventnet.rss.utils.Utils;
import java.util.Collection;
import java.util.Vector;

public class DBPersistence {
   String delimiter = ",";
   String strdel = "'";
   DBAdaptor adaptor;

   public DBPersistence(DBAdaptor adaptor) {
      this.adaptor = adaptor;
   }

   public void addFeedLoginParams(FeedLoginParams params) {
      int port = 80;
      String sqlQuery = "insert into FEED_LOGIN_PARAMS values(";
      long feedLoginId = params.getFeedLoginId();
      String productName = params.getProductName();
      String protocol = params.getProtocol();
      String host = params.getRemoteHost();
      port = params.getRemotePort();
      String userName = params.getUserName();
      String password = params.getPassword();
      password = Utils.convertToNewBase(password);
      String lbuserval = params.getLabelUser();
      String lbpassval = params.getLabelPass();
      String loginUrl = params.getLoginUrl();
      String actionClass = params.getActionClass();
      long proxyid = params.getProxyID();
      String contextPath = params.getContextPath();
      sqlQuery = sqlQuery + this.strdel + feedLoginId + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + this.strdel + productName + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + this.strdel + protocol + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + this.strdel + host + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + port + this.delimiter;
      sqlQuery = sqlQuery + this.strdel + userName + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + this.strdel + password + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + this.strdel + lbuserval + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + this.strdel + lbpassval + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + this.strdel + actionClass + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + this.strdel + loginUrl + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + this.strdel + contextPath + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + proxyid;
      sqlQuery = sqlQuery + ");";

      try {
         this.adaptor.executeQuery(sqlQuery);
      } catch (Exception var21) {
         System.out.println("Exception Occured while executing the sqlQuery" + sqlQuery);
         var21.printStackTrace();
      }
   }

   public void updateFeedLoginParams(FeedLoginParams params) {
      int port = 80;
      String sqlQuery = "update FEED_LOGIN_PARAMS set ";
      long feedLoginId = params.getFeedLoginId();
      String productName = params.getProductName();
      String protocol = params.getProtocol();
      String host = params.getRemoteHost();
      port = params.getRemotePort();
      String userName = params.getUserName();
      String password = params.getPassword();
      password = Utils.convertToNewBase(password);
      String lbuserval = params.getLabelUser();
      String lbpassval = params.getLabelPass();
      String loginUrl = params.getLoginUrl();
      String actionClass = params.getActionClass();
      long proxyid = params.getProxyID();
      String contextPath = params.getContextPath();
      sqlQuery = sqlQuery + "PRODUCT_NAME=" + this.strdel + productName + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "PROTOCOL=" + this.strdel + protocol + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "HOST=" + this.strdel + host + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "PORT=" + port + this.delimiter;
      sqlQuery = sqlQuery + "USERNAME=" + this.strdel + userName + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "PASSWORD=" + this.strdel + password + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "LBUSER=" + this.strdel + lbuserval + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "LBPASS=" + this.strdel + lbpassval + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "ACTION=" + this.strdel + actionClass + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "LOGIN_URL=" + this.strdel + loginUrl + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "CONTEXTPATH=" + this.strdel + contextPath + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "PROXY_ID=" + this.strdel + proxyid + this.strdel;
      sqlQuery = sqlQuery + " where LOGIN_ID=" + this.strdel + feedLoginId + this.strdel;
      sqlQuery = sqlQuery + ";";

      try {
         this.adaptor.executeQuery(sqlQuery);
      } catch (Exception var21) {
         System.out.println("Exception Occured while executing the sqlQuery" + sqlQuery);
         var21.printStackTrace();
      }
   }

   public void deleteFeedLoginParams(Integer loginId) {
      String sqlQuery = "delete from FEED_LOGIN_PARAMS where LOGIN_ID=" + loginId;

      try {
         this.adaptor.executeQuery(sqlQuery);
      } catch (Exception var4) {
         System.out.println("Exception Occured while executing the sqlQuery" + sqlQuery);
         var4.printStackTrace();
      }
   }

   public void addFeedProxyParams(FeedProxyParams params) {
      String proxyUserName = params.getProxyUserName();
      String proxyPassword = params.getProxyPassword();
      String proxyHost = params.getProxyHost();
      int proxyPort = params.getProxyPort();
      String sqlQuery = "insert into FEED_LOGIN_PARAMS set ";
      sqlQuery = sqlQuery + "PROXY_HOST=" + this.strdel + proxyHost + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "PROXY_PORT=" + this.strdel + proxyPort + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "PROXY_USER=" + this.strdel + proxyUserName + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + "PROXY_PASS=" + this.strdel + proxyPassword + this.strdel + this.delimiter;
      sqlQuery = sqlQuery + ";";

      try {
         this.adaptor.executeQuery(sqlQuery);
      } catch (Exception var10) {
         System.out.println("Exception Occured while executing the sqlQuery" + sqlQuery);
         var10.printStackTrace();
      }
   }

   public void updateFeedProxyParams(FeedProxyParams params) {
   }

   public void deleteFeedProxyParams(Integer proxyid) {
   }

   public void addFeedUrl(FeedURL feed) {
      String sqlQuery = "insert into FEED_URL values (";
      this.addFeedUrl(feed, sqlQuery, true);
   }

   public void updateFeedUrl(FeedURL feed) {
      String sqlQuery = "update FEED_URL set ";
      this.addFeedUrl(feed, sqlQuery, false);
   }

   private void addFeedUrl(FeedURL feed, String sqlQuery, boolean addorupdate) {
      long feedid = feed.getFeedID();
      long feedLoginId = feed.getFeedLoginID();
      String feedUrl = feed.getFeedUrl();
      String feedName = feed.getFeedName();
      if (addorupdate) {
         sqlQuery = sqlQuery + feedid + this.delimiter;
         sqlQuery = sqlQuery + feedLoginId + this.delimiter;
         sqlQuery = sqlQuery + this.strdel + feedName + this.strdel + this.delimiter;
         sqlQuery = sqlQuery + this.strdel + feedUrl + this.strdel;
         sqlQuery = sqlQuery + ");";
      } else {
         sqlQuery = sqlQuery + "FEED_ID=" + feedid + this.delimiter;
         sqlQuery = sqlQuery + "LOGIN_ID=" + feedLoginId + this.delimiter;
         sqlQuery = sqlQuery + "FEED_NAME=" + this.strdel + feedName + this.strdel + this.delimiter;
         sqlQuery = sqlQuery + "FEED_URL=" + this.strdel + feedUrl + this.strdel;
         sqlQuery = sqlQuery + " where FEED_NAME=" + this.strdel + feedName + this.strdel;
         sqlQuery = sqlQuery + ";";
      }

      try {
         this.adaptor.executeQuery(sqlQuery);
      } catch (Exception var11) {
         System.out.println("Exception Occured while executing the sqlQuery" + sqlQuery);
         var11.printStackTrace();
      }
   }

   public void deleteFeedUrl(long feedId) {
      String sqlQuery = "delete from FEED_URL where FEED_ID=" + feedId;

      try {
         this.adaptor.executeQuery(sqlQuery);
      } catch (Exception var5) {
         System.out.println("Exception Occured while executing the sqlQuery" + sqlQuery);
         var5.printStackTrace();
      }
   }

   public Collection getFeedObjects() {
      String sqlQuery = "select * from FEED_LOGIN_PARAMS;";
      return this.getFeedCollection(sqlQuery);
   }

   public Collection getFeedObjects(String productName) {
      String sqlQuery = "select * from FEED_LOGIN_PARAMS where PRODUCT_NAME='";
      sqlQuery = sqlQuery + productName + "'";
      sqlQuery = sqlQuery + ";";
      return this.getFeedCollection(sqlQuery);
   }

   private Collection getFeedCollection(String sqlQuery) {
      Vector feedLoginRows = null;
      Collection coll = new Vector();

      try {
         this.adaptor.executeQuery(sqlQuery);
         feedLoginRows = this.adaptor.getRows();
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      if (feedLoginRows != null && feedLoginRows.size() > 0) {
         FeedObject feed = new FeedObject();
         FeedProxyParams proxyParams = null;
         Collection feedCol = new Vector();
         int size = feedLoginRows.size();

         for (int i = 0; i < size; i++) {
            Vector temp = (Vector)feedLoginRows.elementAt(i);
            FeedLoginParams params = this.convertRowtoLoginParams(temp);
            if (params != null) {
               feedCol = this.getFeedURLObjects(params.getFeedLoginId());
            }

            if (feedCol != null) {
               params.setFeedURLObjects(feedCol);
            }

            if (proxyParams != null) {
               feed.setFeedProxyParams(proxyParams);
            }

            feed.setFeedLoginParams(params);
            coll.add(feed);
         }
      }

      return coll;
   }

   public Object getRowObject(String tableName, String colName, String colValue) {
      Vector rows = null;
      String sqlQuery = "select * from " + tableName + " where " + colName + "='" + colValue + "'";

      try {
         this.adaptor.executeQuery(sqlQuery);
         rows = this.adaptor.getRows();
      } catch (Exception var8) {
         System.out.println("Exception Occured while executing the sqlQuery" + sqlQuery);
         var8.printStackTrace();
         return null;
      }

      if (rows != null && rows.size() > 0) {
         FeedLoginParams params = null;
         FeedURL url = null;
         if (tableName.equals("FEED_LOGIN_PARAMS")) {
            return this.convertRowtoLoginParams((Vector)rows.elementAt(0));
         } else {
            return tableName.equals("FEED_URL") ? this.convertRowtoFeedURL((Vector)rows.elementAt(0)) : null;
         }
      } else {
         return null;
      }
   }

   public Collection getFeedURLObjects(long loginId) {
      Vector feedUrlRows = new Vector();
      Collection coll = new Vector();
      String sqlQuery = "select * from FEED_URL where LOGIN_ID=" + loginId + ";";

      try {
         this.adaptor.executeQuery(sqlQuery);
         feedUrlRows = this.adaptor.getRows();
         int size = feedUrlRows.size();
      } catch (Exception var10) {
         System.out.println("Exception Occured while executing the sqlQuery" + sqlQuery);
         var10.printStackTrace();
      }

      try {
         if (feedUrlRows != null) {
            int size = feedUrlRows.size();

            for (int j = 0; j < size; j++) {
               Vector temp = (Vector)feedUrlRows.elementAt(j);
               FeedURL url = this.convertRowtoFeedURL(temp);
               if (url != null) {
                  coll.add(url);
               }
            }

            return coll;
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return null;
   }

   public FeedProxyParams getFeedProxyParams(long proxyId) {
      Vector feedProxyRows = null;
      String sqlQuery;
      if (proxyId != 0L) {
         sqlQuery = "select * from FEED_PROXY_PARAMS where PROXY_ID=" + proxyId + ";";
      } else {
         sqlQuery = "select * from FEED_PROXY_PARAMS;";
      }

      try {
         this.adaptor.executeQuery(sqlQuery);
         feedProxyRows = this.adaptor.getRows();
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      if (feedProxyRows != null && feedProxyRows.size() > 0) {
         Vector temp = (Vector)feedProxyRows.get(0);
         FeedProxyParams params = new FeedProxyParams();
         params.setProxyHost((String)temp.elementAt(1));
         params.setProxyPort((Integer)temp.elementAt(2));
         params.setProxyUserName((String)temp.elementAt(3));
         params.setProxyPassword((String)temp.elementAt(4));
         return params;
      } else {
         return null;
      }
   }

   private FeedURL convertRowtoFeedURL(Vector vect) {
      try {
         FeedURL url = new FeedURL();
         if (vect != null) {
            url.setFeedID((Long)vect.elementAt(0));
            url.setFeedLoginID((Long)vect.elementAt(1));
            url.setFeedName((String)vect.elementAt(2));
            url.setFeedUrl((String)vect.elementAt(3));
            return url;
         }
      } catch (Exception var3) {
         System.out.println("Exception occured while converting the object to FeedURL");
         var3.printStackTrace();
      }

      return null;
   }

   private FeedLoginParams convertRowtoLoginParams(Vector vect) {
      try {
         FeedLoginParams loginParams = new FeedLoginParams();
         if (vect != null && vect.size() > 0) {
            Long id = (Long)vect.elementAt(0);
            loginParams.setFeedLoginID(id);
            loginParams.setProductName((String)vect.elementAt(1));
            loginParams.setProtocol((String)vect.elementAt(2));
            loginParams.setRemoteHost((String)vect.elementAt(3));
            loginParams.setRemotePort((Integer)vect.elementAt(4));
            loginParams.setUserName((String)vect.elementAt(5));
            String decryptpass = Utils.convertFromBase((String)vect.elementAt(6));
            loginParams.setPassword(decryptpass);
            loginParams.setLabelUser((String)vect.elementAt(7));
            loginParams.setLabelPass((String)vect.elementAt(8));
            loginParams.setActionClass((String)vect.elementAt(9));
            loginParams.setLoginUrl((String)vect.elementAt(10));
            loginParams.setContextPath((String)vect.elementAt(11));
            if ((Long)vect.elementAt(12) == 0L) {
               return loginParams;
            }

            loginParams.setProxyID(((Integer)vect.elementAt(12)).intValue());
            return loginParams;
         }
      } catch (Exception var5) {
         System.out.println("Exception occured while converting the object to FeedLoginParams");
         var5.printStackTrace();
      }

      return null;
   }
}
