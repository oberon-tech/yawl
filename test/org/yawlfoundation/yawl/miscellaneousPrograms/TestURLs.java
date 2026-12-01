package org.yawlfoundation.yawl.miscellaneousPrograms;

import static org.yawlfoundation.yawl.util.HttpUtil.YAWL_WEBAPP_HOST;
import static org.yawlfoundation.yawl.util.HttpUtil.YAWL_WEBAPP_PORT;

import java.net.MalformedURLException;
import java.net.URL;

/**
 * 
 * @author Lachlan Aldred
 * Date: 18/02/2004
 * Time: 12:32:20
 * 
 */
public class TestURLs {
    public static void main(String[] args) {
        URL u1;
        try {
            u1 = new URL("http://" + YAWL_WEBAPP_HOST + ":" + YAWL_WEBAPP_PORT + "/yawl/ia/B.xml!@#$%^&*():t1/http://dfsedf.dfs.dfsd");
        } catch (MalformedURLException e) {
            e.printStackTrace();
        }
    }
}
