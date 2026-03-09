package com.adventnet.rss.parser;

import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.ParseException;
import com.adventnet.rss.core.RssParserIF;
import com.adventnet.rss.impl.Channel;
import com.adventnet.rss.impl.Item;
import com.adventnet.rss.xml.XMLDataReader;
import com.adventnet.rss.xml.XMLNode;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collection;
import java.util.Enumeration;
import java.util.Vector;

public class RssParser implements RssParserIF {
   public ChannelIF parse(InputStream instream) throws IOException, ParseException {
      ChannelIF channel = null;

      try {
         XMLDataReader reader = new XMLDataReader(instream);
         if (reader != null) {
            Vector childNodes = reader.getRootChildNodes();
            System.out.println("The vector size is " + childNodes.size());
            Enumeration en = childNodes.elements();

            while (en.hasMoreElements()) {
               XMLNode rowNode = (XMLNode)en.nextElement();
               System.out.println(rowNode.toString());
               if (rowNode.getNodeType() == 1 && rowNode.getNodeName().equalsIgnoreCase("channel")) {
                  channel = this.getChannelObject(rowNode);
               }
            }

            System.out.println(channel.toString());
            return channel;
         } else {
            return channel;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         throw new ParseException(var7);
      }
   }

   private ChannelIF getChannelObject(XMLNode channelNode) {
      ChannelIF channel = new Channel();
      Collection itemObjects = null;

      try {
         if (channelNode != null) {
            Vector childNodes = channelNode.getChildNodes();
            System.out.println("The vector size is " + childNodes.size());
            Enumeration en = childNodes.elements();

            while (en.hasMoreElements()) {
               XMLNode rowNode = (XMLNode)en.nextElement();
               if (rowNode.getNodeType() == 1) {
                  if (rowNode.getNodeName().equalsIgnoreCase("title")) {
                     String nodeValue = rowNode.getNodeValue();
                     channel.setTitle(nodeValue);
                  } else if (rowNode.getNodeName().equalsIgnoreCase("description")) {
                     String var27 = rowNode.getNodeValue();
                     channel.setDescription(var27);
                  } else if (rowNode.getNodeName().equalsIgnoreCase("link")) {
                     String var26 = rowNode.getNodeValue();
                     channel.setLocation(new URL(var26));
                  } else if (rowNode.getNodeName().equalsIgnoreCase("copyright")) {
                     String var25 = rowNode.getNodeValue();
                     channel.setCopyright(var25);
                  } else if (rowNode.getNodeName().equalsIgnoreCase("managingEditor")) {
                     String var24 = rowNode.getNodeValue();
                     channel.setCreator(var24);
                  } else if (rowNode.getNodeName().equalsIgnoreCase("webMaster")) {
                     String var23 = rowNode.getNodeValue();
                     channel.setPublisher(var23);
                  } else if (rowNode.getNodeName().equalsIgnoreCase("pubDate")) {
                     String var22 = rowNode.getNodeValue();
                  } else if (rowNode.getNodeName().equalsIgnoreCase("lastBuildDate")) {
                     String var21 = rowNode.getNodeValue();
                  } else if (rowNode.getNodeName().equalsIgnoreCase("docs")) {
                     String var20 = rowNode.getNodeValue();
                     channel.setDocs(var20);
                  } else if (rowNode.getNodeName().equalsIgnoreCase("ttl")) {
                     String var19 = rowNode.getNodeValue();
                  } else if (rowNode.getNodeName().equalsIgnoreCase("item")) {
                     Vector itemNodes = rowNode.getChildNodes();
                     if (itemObjects == null) {
                        itemObjects = new Vector();
                     }

                     Item item = new Item();
                     Enumeration itemEn = itemNodes.elements();

                     while (itemEn.hasMoreElements()) {
                        XMLNode itemNode = (XMLNode)itemEn.nextElement();
                        if (itemNode.getNodeType() == 1) {
                           if (itemNode.getNodeName().equalsIgnoreCase("title")) {
                              String nodeValue = itemNode.getNodeValue();
                              item.setTitle(nodeValue);
                           } else if (itemNode.getNodeName().equalsIgnoreCase("description")) {
                              String var14 = itemNode.getNodeValue();
                              item.setDescription(var14);
                           } else if (itemNode.getNodeName().equalsIgnoreCase("link")) {
                              String var15 = itemNode.getNodeValue();
                              item.setLink(new URL(var15));
                           } else if (itemNode.getNodeName().equalsIgnoreCase("author")) {
                              String var16 = itemNode.getNodeValue();
                              item.setCreator(var16);
                           } else if (itemNode.getNodeName().equalsIgnoreCase("pubDate")) {
                              String var17 = itemNode.getNodeValue();
                           } else if (itemNode.getNodeName().equalsIgnoreCase("guid")) {
                              String var18 = itemNode.getNodeValue();
                              item.setGuid(var18);
                              String boolstr = (String)itemNode.getAttribute("isPermaLink");
                              if (boolstr != null) {
                                 if (boolstr.equals("true")) {
                                    item.setPermaLink(true);
                                 } else {
                                    item.setPermaLink(false);
                                 }
                              }
                           }
                        }
                     }

                     System.out.println("The guid is " + item.getGuid());
                     itemObjects.add(item);
                  }
               }
            }

            if (itemObjects != null) {
               channel.setItems(itemObjects);
            }
         }

         return channel;
      } catch (Exception var13) {
         var13.printStackTrace();
         return null;
      }
   }
}
