package fin.onlineshop.order.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

// Kako gost dokazuje da je porudzbina njegova: server u njegovu sesiju (JSESSIONID, HttpOnly) upise ID porudzbine
// kad je gost napravi ili kad je pronadje brojem i emailom (POST /api/orders/track).
// ID iz URL-a sam po sebi ne daje pristup nicemu (IDOR, pretnja 10).
@Component
public class GuestOrderAccess {

    private static final String ATTRIBUTE = "GUEST_ORDER_IDS";
    private static final int MAX_IDS = 20;

    @SuppressWarnings("unchecked")
    public void grant(HttpServletRequest request, Long orderId)
    {
        HttpSession session = request.getSession(true);
        Set<Long> ids = (Set<Long>) session.getAttribute(ATTRIBUTE);
        if (ids == null)
        {
            ids = new LinkedHashSet<>();
        }
        ids.add(orderId);
        if (ids.size() > MAX_IDS)
        {
            Iterator<Long> oldest = ids.iterator();
            oldest.next();
            oldest.remove();
        }
        session.setAttribute(ATTRIBUTE, ids);
    }

    @SuppressWarnings("unchecked")
    public boolean has(HttpServletRequest request, Long orderId)
    {
        HttpSession session = request.getSession(false);
        if (session == null)
        {
            return false;
        }
        Set<Long> ids = (Set<Long>) session.getAttribute(ATTRIBUTE);
        return ids != null && ids.contains(orderId);
    }
}
