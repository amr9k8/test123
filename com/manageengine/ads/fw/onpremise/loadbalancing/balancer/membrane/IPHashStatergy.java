package com.manageengine.ads.fw.onpremise.loadbalancing.balancer.membrane;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.predic8.membrane.core.exchange.AbstractExchange;
import com.predic8.membrane.core.exchange.Exchange;
import com.predic8.membrane.core.interceptor.balancer.EmptyNodeListException;
import com.predic8.membrane.core.interceptor.balancer.LoadBalancingInterceptor;
import com.predic8.membrane.core.interceptor.balancer.Node;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IPHashStatergy extends ADSCustomDispatchStrategy {
   protected static Logger logger = Logger.getLogger("LBLogger");
   private JSONArray ipVsNodeList = new JSONArray();
   private static final String FROM_IP = "FROM_IP";
   private static final String TO_IP = "TO_IP";
   private static final String NODE_HOST = "NODE_HOST";
   private static final String NODE_PORT = "NODE_PORT";

   public IPHashStatergy() {
      this.updateValues();
   }

   @Override
   public void done(AbstractExchange exc) {
   }

   @Override
   public Node dispatch(LoadBalancingInterceptor interceptor, Exchange exc) throws EmptyNodeListException {
      try {
         String remoteIP = exc.getRemoteAddrIp();
         return this.getDispatchNode((ADSLoadBalancingInterceptor)interceptor, remoteIP);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Error in dispatch of IPHASH, ", var4.getMessage());
         return null;
      }
   }

   private Node getDispatchNode(ADSLoadBalancingInterceptor adsInterceptor, String remoteIP) throws UnknownHostException {
      for (int i = 0; i < this.ipVsNodeList.length(); i++) {
         JSONObject ipVsNodes = this.ipVsNodeList.getJSONObject(i);
         String fromIP = ipVsNodes.optString("FROM_IP", null);
         String toIP = ipVsNodes.optString("TO_IP", null);
         String nodeHost = ipVsNodes.optString("NODE_HOST", null);
         int nodePort = ipVsNodes.optInt("NODE_PORT", 0);
         if (isIPInRange(InetAddress.getByName(fromIP), InetAddress.getByName(toIP), InetAddress.getByName(remoteIP))) {
            try {
               Node node = adsInterceptor.getNode(nodeHost, nodePort);
               logger.log(Level.FINE, "IPhash found node {0}:{1} for IP : {2}", new Object[]{nodeHost, nodePort, remoteIP});
               if (!node.isDown()) {
                  return node;
               }

               logger.log(Level.FINE, "Node {0}:{1} is down", new Object[]{nodeHost, nodePort});
            } catch (Exception var10) {
               logger.log(Level.INFO, "Error getting node {0}:{1}", new Object[]{nodeHost, nodePort});
            }
         }
      }

      logger.log(Level.FINE, "IPhash not found node found for IP : {0}", remoteIP);
      return null;
   }

   private static boolean isIPInRange(InetAddress startIP, InetAddress endIP, InetAddress givenIP) {
      byte[] startIPBytes = startIP.getAddress();
      long startIPValue = 0L;

      for (byte ipBytes : startIPBytes) {
         startIPValue <<= 8;
         startIPValue |= ipBytes & 255;
      }

      byte[] endIPBytes = endIP.getAddress();
      long endIPValue = 0L;

      for (byte ipBytes : endIPBytes) {
         endIPValue <<= 8;
         endIPValue |= ipBytes & 255;
      }

      byte[] givenIPBytes = givenIP.getAddress();
      long givenIPValue = 0L;

      for (byte ipBytes : givenIPBytes) {
         givenIPValue <<= 8;
         givenIPValue |= ipBytes & 255;
      }

      return startIPValue <= givenIPValue && givenIPValue <= endIPValue;
   }

   @Override
   public void updateValues() {
      this.ipVsNodeList = new JSONArray();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSClusterIPRangeVsNode"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addJoin(new Join("ADSClusterIPRangeVsNode", "ADSClusterNodeDetails", new String[]{"NODE_ID"}, new String[]{"NODE_ID"}, 2));
         query.addSortColumn(new SortColumn(new Column("ADSClusterIPRangeVsNode", "ID"), Boolean.TRUE));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!dataObj.isEmpty()) {
            Iterator<?> strategyrows = dataObj.getRows("ADSClusterIPRangeVsNode");

            while (strategyrows.hasNext()) {
               Row strategyrow = (Row)strategyrows.next();
               String fromIP = (String)strategyrow.get("FROM_IP");
               String toIP = (String)strategyrow.get("TO_IP");
               Iterator<?> noderows = dataObj.getRows("ADSClusterNodeDetails", strategyrow);

               while (noderows.hasNext()) {
                  Row noderow = (Row)noderows.next();
                  JSONObject ipVsNodes = new JSONObject();
                  ipVsNodes.put("FROM_IP", fromIP);
                  ipVsNodes.put("TO_IP", toIP);
                  ipVsNodes.put("NODE_HOST", (String)noderow.get("NODE_IP"));
                  ipVsNodes.put("NODE_PORT", (Integer)noderow.get("NODE_PORT"));
                  this.ipVsNodeList.put(ipVsNodes);
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Error in updateValues in IPHashStatergy ", var10.getMessage());
      }
   }
}
