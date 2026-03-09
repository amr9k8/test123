package com.adventnet.rss.feeder;

import com.adventnet.rss.impl.Channel;
import com.adventnet.rss.impl.Item;
import java.util.Vector;

public class RssFeedCreator {
   public StringBuffer createRssFeed(Channel channel) {
      StringBuffer buffer = new StringBuffer();
      String xmlVer = "<!--?xml version=\"1.0\"-->\r\n";
      String startStr = "<rss version=\"2.0\">\r\n";
      String endStr = "</rss>\r\n";
      buffer.append(xmlVer);
      buffer.append(startStr);
      StringBuffer chBuf = this.createChannelBuffer(channel);
      if (chBuf != null) {
         buffer.append(chBuf);
      }

      buffer.append(endStr);
      return buffer;
   }

   private StringBuffer createChannelBuffer(Channel ch) {
      if (ch == null) {
         return null;
      } else {
         StringBuffer chBuffer = new StringBuffer();
         chBuffer.append("<channel>\r\n");
         if (ch.getTitle() != null) {
            chBuffer.append("<title>");
            chBuffer.append(ch.getTitle());
            chBuffer.append("</title>\r\n");
         }

         if (ch.getSite() != null) {
            chBuffer.append("<link>");
            chBuffer.append(ch.getSite().toString());
            chBuffer.append("</link>\r\n");
         }

         if (ch.getDescription() != null) {
            chBuffer.append("<description>");
            chBuffer.append(ch.getDescription());
            chBuffer.append("</description>\r\n");
         }

         if (ch.getCopyright() != null) {
            chBuffer.append("<copyright>");
            chBuffer.append(ch.getCopyright());
            chBuffer.append("</copyright>\r\n");
         }

         if (ch.getCreator() != null) {
            chBuffer.append("<managingEditor>");
            chBuffer.append(ch.getCreator());
            chBuffer.append("</managingEditor>\r\n");
         }

         if (ch.getPublisher() != null) {
            chBuffer.append("<webMaster>");
            chBuffer.append(ch.getPublisher());
            chBuffer.append("</webMaster>\r\n");
         }

         if (ch.getPubDate() != null) {
            chBuffer.append("<pubDate>");
            chBuffer.append(ch.getPubDate());
            chBuffer.append("</pubDate>\r\n");
         }

         if (ch.getLastBuildDate() != null) {
            chBuffer.append("<lastBuildDate>");
            chBuffer.append(ch.getLastBuildDate());
            chBuffer.append("</lastBuildDate>\r\n");
         }

         if (ch.getDocs() != null) {
            chBuffer.append("<docs>");
            chBuffer.append(ch.getDocs());
            chBuffer.append("</docs>\r\n");
         }

         chBuffer.append("<ttl>");
         chBuffer.append(ch.getTtl());
         chBuffer.append("</ttl>\r\n");
         if (ch.getItems() != null && ch.getItems().size() > 0) {
            StringBuffer itemBuf = this.createItemBuffer((Vector)ch.getItems());
            if (itemBuf != null) {
               chBuffer.append(itemBuf);
            }
         }

         chBuffer.append("</channel>\r\n");
         return chBuffer;
      }
   }

   private StringBuffer createItemBuffer(Vector coll) {
      if (coll == null) {
         return null;
      } else {
         StringBuffer itemBuffer = new StringBuffer();
         int size = coll.size();
         if (size > 0) {
            for (int i = 0; i < size; i++) {
               Item item = (Item)coll.get(i);
               StringBuffer itemBuf = this.createItemBuffer(item);
               if (itemBuf != null) {
                  itemBuffer.append(itemBuf);
               }
            }

            return itemBuffer;
         } else {
            return null;
         }
      }
   }

   private StringBuffer createItemBuffer(Item item) {
      if (item == null) {
         return null;
      } else {
         StringBuffer itemBuf = new StringBuffer();
         itemBuf.append("<item>\r\n");
         if (item.getTitle() != null) {
            itemBuf.append("<title>");
            itemBuf.append(item.getTitle());
            itemBuf.append("</title>\r\n");
         }

         if (item.getLink() != null) {
            itemBuf.append("<link>");
            itemBuf.append(item.getLink());
            itemBuf.append("</link>\r\n");
         }

         if (item.getDescription() != null) {
            itemBuf.append("<description>");
            itemBuf.append(item.getDescription());
            itemBuf.append("</description>\r\n");
         }

         if (item.getCreator() != null) {
            itemBuf.append("<author>");
            itemBuf.append(item.getCreator());
            itemBuf.append("</author>\r\n");
         }

         if (item.getGuid() != null) {
            itemBuf.append("<guid ");
            itemBuf.append("isPermaLink=\"");
            itemBuf.append(item.isPermaLink());
            itemBuf.append("\">");
            itemBuf.append(item.getGuid());
            itemBuf.append("</guid>\r\n");
         }

         if (item.getDate() != null) {
            itemBuf.append("<pubDate>");
            itemBuf.append(item.getDate().toString());
            itemBuf.append("</pubDate>\r\n");
         }

         itemBuf.append("</item>\r\n");
         return itemBuf;
      }
   }
}
