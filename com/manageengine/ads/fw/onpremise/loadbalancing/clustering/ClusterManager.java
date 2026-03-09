package com.manageengine.ads.fw.onpremise.loadbalancing.clustering;

import com.adventnet.persistence.PersistenceUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterException;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Address;
import org.jgroups.JChannel;
import org.jgroups.MembershipListener;
import org.jgroups.Message;
import org.jgroups.PhysicalAddress;
import org.jgroups.View;
import org.jgroups.blocks.MessageDispatcher;
import org.jgroups.blocks.RequestOptions;
import org.jgroups.blocks.ResponseMode;
import org.jgroups.blocks.executor.ExecutionRunner;
import org.jgroups.blocks.executor.ExecutionService;
import org.jgroups.blocks.locking.LockService;
import org.jgroups.conf.ClassConfigurator;
import org.jgroups.protocols.AUTH;
import org.jgroups.protocols.CENTRAL_EXECUTOR;
import org.jgroups.protocols.CENTRAL_LOCK;
import org.jgroups.protocols.MERGE3;
import org.jgroups.protocols.TCPPING;
import org.jgroups.protocols.TP;
import org.jgroups.protocols.pbcast.GMS;
import org.jgroups.protocols.pbcast.NAKACK2;
import org.jgroups.protocols.rules.SUPERVISOR;
import org.jgroups.stack.IpAddress;
import org.jgroups.util.Rsp;
import org.jgroups.util.RspList;
import org.jgroups.util.Util;

public class ClusterManager {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static ClusterManager clusterManager = null;
   private JChannel jChannel = null;
   private MessageDispatcher msgDispatcher = null;
   private String clusterName = "ADSCluster";
   private ExecutionService executionService = null;
   private ExecutionRunner executionRunner = null;
   private MembershipListener membershipListener = null;
   private LockService lockService = null;

   private ClusterManager() {
   }

   public static ClusterManager getInstance() {
      if (clusterManager == null) {
         clusterManager = new ClusterManager();
      }

      return clusterManager;
   }

   public Address getPrimaryNodeAddress() {
      return getInstance().getAddress(ClusterUtil.getPrimaryNodeName());
   }

   public void createChannel(List<String> membersHostName, String bindAddress, String name) throws Exception {
      if (this.jChannel != null) {
         if (this.jChannel.isOpen()) {
            this.jChannel.close();
         }

         if (this.jChannel.isClosed()) {
            this.jChannel = null;
            this.msgDispatcher = null;
            this.executionRunner = null;
            this.executionService = null;
         }
      }

      String bindAddr = this.getPreferredAddr(bindAddress);
      System.setProperty("jgroups.external_addr", bindAddr);

      try {
         ClusterUtil.setClusterParam("BIND_ADDR_" + ClusterUtil.getCurrNodeName(), InetAddress.getByName(bindAddr).getHostAddress());
      } catch (Exception var22) {
         logger.log(Level.INFO, "", (Throwable)var22);
      }

      if (this.jChannel == null) {
         this.jChannel = new JChannel(ClusterUtil.getClusterParam("CLUSTER_PROPS_XML", "tcp.xml"));
      }

      this.jChannel.getProtocolStack().getTransport().setBindAddress(Inet4Address.getByName(ClusterUtil.getClusterParam("ANYLOCAL_ADDR")));
      AUTH auth = new AUTH();
      auth.setAuthToken(new CustomAuthToken());
      if (ClassConfigurator.getProtocolId(JGEncrypt.class) == 0) {
         ClassConfigurator.addProtocol((short)513, JGEncrypt.class);
      }

      JGEncrypt symEncrypt = new JGEncrypt();
      symEncrypt.setLevel(Level.SEVERE.getName());
      CENTRAL_EXECUTOR centralExecutor = new CENTRAL_EXECUTOR();
      MERGE3 merge3 = (MERGE3)this.jChannel.getProtocolStack().findProtocol(MERGE3.class);
      merge3.setMinInterval(5000L);
      merge3.setMaxInterval(8000L);
      GMS gms = (GMS)this.jChannel.getProtocolStack().findProtocol(GMS.class);
      gms.setJoinTimeout(6000L);
      CENTRAL_LOCK central_lock = new CENTRAL_LOCK();
      central_lock.setNumberOfBackups(2);
      SUPERVISOR supervisor = new SUPERVISOR();
      int port = 7800;

      while (!PersistenceUtil.isPortFree(port)) {
         port++;
      }

      String customPort = StartupUtil.getProductDetails("CLUSTER_PORT");
      if (customPort != null) {
         port = Integer.valueOf(customPort);
      }

      this.jChannel.getProtocolStack().getTransport().setBindPort(port);
      if (membersHostName != null && membersHostName.size() > 0) {
         TCPPING tcpping = (TCPPING)this.jChannel.getProtocolStack().findProtocol(TCPPING.class);
         List<PhysicalAddress> addresses = new ArrayList<>();
         int discoveryPort = customPort != null ? port : 7800;

         for (String hostName : membersHostName) {
            try {
               addresses.add(new IpAddress(hostName, discoveryPort));
               InetAddress[] addrs = InetAddress.getAllByName(hostName);

               for (int i = 0; addrs != null && i < addrs.length; i++) {
                  String ip = addrs[i].getHostAddress();
                  addresses.add(new IpAddress(ip, discoveryPort));
               }
            } catch (UnknownHostException var23) {
               logger.log(Level.INFO, "Ignoring this unknown host - {0} {1}", new Object[]{hostName, var23.getMessage()});
            } catch (Exception var24) {
               logger.log(Level.INFO, "", var24.getMessage());
            }
         }

         tcpping.setInitialHosts(addresses);
      }

      this.jChannel.getProtocolStack().insertProtocol(supervisor, 1, TP.class);
      this.jChannel.getProtocolStack().insertProtocol(auth, 2, GMS.class);
      this.jChannel.getProtocolStack().insertProtocol(symEncrypt, 2, NAKACK2.class);
      this.jChannel.getProtocolStack().insertProtocolAtTop(centralExecutor);
      this.jChannel.getProtocolStack().insertProtocolAtTop(central_lock);
      this.jChannel.setName(name);
      auth.init();
      symEncrypt.init();
      centralExecutor.init();
      central_lock.init();
      supervisor.init();
      supervisor.installRule(30000L, new NodeStatusUpdater());
      this.executionService = new ExecutionService(this.jChannel);
      this.lockService = new LockService(this.jChannel);
   }

   private String getPreferredAddr(String bindAddress) throws ClusterException {
      ArrayList<InetAddress> linkLocal = new ArrayList<>();
      ArrayList<InetAddress> siteLocal = new ArrayList<>();
      ArrayList<InetAddress> otherAddr = new ArrayList<>();
      String retAddr = null;

      try {
         InetAddress addr = Inet4Address.getByName(bindAddress);
         if (!addr.isAnyLocalAddress() && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
            retAddr = bindAddress;
         } else {
            InetAddress[] addresses = InetAddress.getAllByName(bindAddress);

            for (InetAddress address : addresses) {
               if (address.isLinkLocalAddress()) {
                  linkLocal.add(address);
               } else if (address.isSiteLocalAddress()) {
                  siteLocal.add(address);
               } else if (!address.isAnyLocalAddress() || !address.isLoopbackAddress()) {
                  otherAddr.add(address);
               }
            }

            if (siteLocal.size() > 0) {
               retAddr = siteLocal.get(0).getHostAddress();
            } else if (otherAddr.size() > 0) {
               retAddr = otherAddr.get(0).getHostAddress();
            } else {
               if (linkLocal.size() <= 0) {
                  throw new ClusterException("ads.cluster.clustering.cannot_start_cluster");
               }

               retAddr = linkLocal.get(0).getHostAddress();
            }
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "", var12.getMessage());
      }

      return retAddr;
   }

   public void connect() throws Exception {
      if (this.jChannel == null) {
         throw new IllegalStateException("Channel is not created");
      } else {
         if (!this.jChannel.isConnected() && !this.jChannel.isConnecting()) {
            this.jChannel.connect(this.getClusterName());
            this.jChannel.setDiscardOwnMessages(true);
         }
      }
   }

   public void startCluster(List<String> memberHostNames, String bindAddress, String nodeName) throws Exception {
      this.createChannel(memberHostNames, bindAddress, nodeName);
      this.createAndRegisterMsgDispacther();
      this.connect();
   }

   public MessageDispatcher createAndRegisterMsgDispacther() {
      if (this.jChannel == null) {
         throw new IllegalStateException("channel is not created ");
      } else {
         this.membershipListener = new DefaultMembershipListener();
         this.msgDispatcher = new MessageDispatcher(this.jChannel, null, this.membershipListener, new BaseRequestHandler());
         return this.msgDispatcher;
      }
   }

   public MessageDispatcher getMsgDispatcher() {
      return this.msgDispatcher;
   }

   public void castMessageToAllNodes(String operation, Object data) throws Exception {
      HashMap<String, Object> map = ClusterUtil.constructData(operation, data);
      this.sendMessageAsync(map, (List<Address>)null);
   }

   public RspList<Object> sendMessage(HashMap<String, Object> data, List<Address> destAddresses, long timeout) throws Exception {
      this.clusterPreCheck();
      ByteArrayOutputStream baos = SerializationUtil.serialize(data);
      Message message = new Message();
      message.setBuffer(baos.toByteArray());
      timeout = timeout < 0L ? 30000L : timeout;
      RequestOptions requestOptions = new RequestOptions(ResponseMode.GET_ALL, timeout, true);
      return this.msgDispatcher.castMessage(destAddresses, message, requestOptions);
   }

   public Message sendMessage(HashMap<String, Object> data, Address address, long timeout) throws Exception {
      this.clusterPreCheck();
      ByteArrayOutputStream baos = SerializationUtil.serialize(data);
      Message message = new Message(address, baos.toByteArray());
      timeout = timeout < 0L ? 30000L : timeout;
      RequestOptions requestOptions = new RequestOptions(ResponseMode.GET_ALL, timeout, true);
      requestOptions.setAnycasting(true);
      requestOptions.setMode(ResponseMode.GET_ALL);
      return (Message)this.msgDispatcher.sendMessage(message, requestOptions);
   }

   public RspList<Object> sendMessage(HashMap<String, Object> data, List<String> nodeNames) throws Exception {
      this.clusterPreCheck();
      List<Address> destAddresses = this.getAddresses(nodeNames);
      ByteArrayOutputStream baos = SerializationUtil.serialize(data);
      Message message = new Message();
      message.setBuffer(baos.toByteArray());
      long timeout = 30000L;
      RequestOptions requestOptions = new RequestOptions(ResponseMode.GET_ALL, timeout, true);
      return this.msgDispatcher.castMessage(destAddresses, message, requestOptions);
   }

   public Message sendMessage(HashMap<String, Object> data, String nodeName) throws Exception {
      this.clusterPreCheck();
      Address address = this.getAddress(nodeName);
      ByteArrayOutputStream baos = SerializationUtil.serialize(data);
      Message message = new Message();
      message.setBuffer(baos.toByteArray());
      message.setDest(address);
      long timeout = 30000L;
      RequestOptions requestOptions = new RequestOptions(ResponseMode.GET_ALL, timeout, true);
      return (Message)this.msgDispatcher.sendMessage(message, requestOptions);
   }

   public void sendMessageAsync(HashMap<String, Object> data, List<Address> destAddresses) throws Exception {
      this.clusterPreCheck();
      ByteArrayOutputStream baos = SerializationUtil.serialize(data);
      Message message = new Message();
      message.setBuffer(baos.toByteArray());
      RequestOptions requestOptions = new RequestOptions();
      requestOptions.setAnycasting(true);
      requestOptions.setMode(ResponseMode.GET_NONE);
      this.msgDispatcher.castMessage(destAddresses, message, requestOptions);
   }

   public Object sendMessage(String nodeName, String operation, Object data) throws Exception {
      this.clusterPreCheck();
      HashMap<String, Object> map = ClusterUtil.constructData(operation, data);
      Message retMsg = this.sendMessage(map, nodeName);
      Map<String, Object> result = SerializationUtil.deserailize(retMsg.getBuffer());
      return result.get("RESPONSE_DATA");
   }

   public Map<String, Object> sendMessage(ArrayList<String> nodeNameList, String operation, Object data) throws Exception {
      this.clusterPreCheck();
      Map<String, Object> result = new HashMap<>();
      HashMap<String, Object> map = ClusterUtil.constructData(operation, data);

      for (Rsp<Object> response : this.sendMessage(map, nodeNameList)) {
         String nodeName = response.getSender().toString();
         if (!response.hasException()) {
            Message retMsg = (Message)response.getValue();
            Map<String, Object> message = SerializationUtil.deserailize(retMsg.getBuffer());
            Object msg = message.get("RESPONSE_DATA");
            result.put(nodeName, msg);
         } else {
            result.put(nodeName, response.getException());
         }
      }

      return result;
   }

   private List<Address> getAddresses(List<String> nodeNames) {
      if (this.jChannel.isConnected() && nodeNames != null) {
         List<Address> addresses = new ArrayList<>();

         for (int i = 0; i < nodeNames.size(); i++) {
            addresses.add(this.getAddress(nodeNames.get(i)));
         }

         return addresses;
      } else {
         return null;
      }
   }

   public Address getAddress(String logicalName) {
      if (this.jChannel != null && this.jChannel.isConnected()) {
         for (Address address : this.jChannel.getView().getMembers()) {
            if (logicalName.equals(this.jChannel.getName(address))) {
               return address;
            }
         }
      }

      return null;
   }

   public String getName(Address address) {
      return this.jChannel != null && this.jChannel.isConnected() ? this.jChannel.getName(address) : null;
   }

   public ExecutionService getExecutionService() {
      if (this.executionRunner == null) {
         this.executionRunner = new ExecutionRunner(this.jChannel);
         Executors.newFixedThreadPool(1).submit(this.executionRunner);
      }

      return this.executionService;
   }

   public Address getAddress() {
      if (this.jChannel != null && !this.jChannel.isClosed()) {
         return this.jChannel.getAddress();
      } else {
         throw new IllegalStateException("Channel is either null or closed");
      }
   }

   public int getTransportBindPort() {
      if (this.jChannel != null && !this.jChannel.isClosed()) {
         return this.jChannel.getProtocolStack().getTransport().getBindPort();
      } else {
         throw new IllegalStateException("Channel is either null or closed");
      }
   }

   public boolean isActive() {
      return this.jChannel != null && this.jChannel.isConnected();
   }

   private void clusterPreCheck() {
      if (this.jChannel == null || !this.jChannel.isConnected()) {
         throw new IllegalStateException("JChannel not created or started");
      } else if (this.msgDispatcher == null) {
         throw new IllegalStateException("Message dispatcher not created");
      }
   }

   public void stop() {
      Util.close(new Closeable[]{this.msgDispatcher, this.jChannel});
   }

   public LockService getLockService() {
      return this.lockService;
   }

   public void lock(String lockName) throws InterruptedException {
      if (this.lockService != null) {
         this.lockService.getLock(lockName).tryLock(60L, TimeUnit.SECONDS);
      }
   }

   public void unlock(String lockName) {
      if (this.lockService != null) {
         this.lockService.getLock(lockName).unlock();
      }
   }

   public String getClusterName() {
      return ClusterUtil.getClusterParam("CLUSTER_NAME", this.clusterName);
   }

   public List<Address> getAddrOfNodes(List<String> nodeList) {
      ArrayList<Address> addrOfnodesWithDB = new ArrayList<>();
      List<Address> addresses = getInstance().getMsgDispatcher().getChannel().getView().getMembers();

      for (int i = 0; i < addresses.size(); i++) {
         Address address = addresses.get(i);
         String name = getInstance().getMsgDispatcher().getChannel().getName(address);
         if (nodeList.contains(name)) {
            addrOfnodesWithDB.add(address);
         }
      }

      return addrOfnodesWithDB;
   }

   public List<String> getNodeNames(List<Address> addresses) {
      List<String> nodeNames = new ArrayList<>();

      for (int i = 0; i < addresses.size(); i++) {
         nodeNames.add(this.getName(addresses.get(i)));
      }

      return nodeNames;
   }

   public View getCurrentView() {
      return this.jChannel != null && this.jChannel.isConnected() ? this.jChannel.getView() : null;
   }
}
