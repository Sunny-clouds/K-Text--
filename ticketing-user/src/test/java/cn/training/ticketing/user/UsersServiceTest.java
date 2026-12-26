package cn.training.ticketing.user;

import cn.training.ticketing.common.cache.AccessCache;
import cn.training.ticketing.common.dto.RbacDTO.*;
import cn.training.ticketing.common.entity.Users;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.common.security.CurrentUser;
import cn.training.ticketing.common.vo.RbacVO.*;
import cn.training.ticketing.user.mapper.UsersMapper;
import cn.training.ticketing.user.service.impl.UsersServiceImpl;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 模拟持久层和当前登录身份，覆盖自我保护、委派范围、多角色分配以及停用后的缓存检查。 */
class UsersServiceTest {
    private final UsersMapper db = mock(UsersMapper.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final AccessCache cache = mock(AccessCache.class);
    private final UsersServiceImpl service = new UsersServiceImpl(db, current, cache);

    private void operator(String code, String role) {
        Users actor = new Users();
        actor.setEnabled(1);
        when(current.id()).thenReturn("me");
        when(db.find("me")).thenReturn(actor);
        when(db.permissions("me")).thenReturn(List.of(code));
        when(db.roles("me")).thenReturn(List.of(role));
    }

    @Test
    void cannotDisableSelf() {
        operator("system:user:enable","ADMIN");
        assertThrows(BusinessException.class, () -> service.enable("me",new Enabled(false)));
        verify(db,never()).enable(anyString(),anyBoolean());
    }

    @Test
    void delegatedOperatorCannotGrantSystemPrivileges() {
        operator("system:role:assign-permission","CUSTOM");
        when(db.role(6)).thenReturn(new Role(6,"NEW","新角色","",1));
        when(db.catalog()).thenReturn(List.of(new Permission(1,"system:user:list","用户列表","用户")));
        assertThrows(BusinessException.class, () -> service.grant(6,new Assignment(Set.of(1L))));
        verify(db,never()).clearGrants(anyLong());
    }

    @Test
    void assignmentBumpsVersionAndAcceptsMultipleRoles() {
        operator("system:user:assign-role","ADMIN");
        when(db.find("other")).thenReturn(new Users());
        when(db.role(1)).thenReturn(new Role(1,"BUYER","买家","",1));
        when(db.role(2)).thenReturn(new Role(2,"ORGANIZER","主办方","",1));
        var ids = Set.of(1L,2L);
        service.assign("other",new Assignment(ids));
        verify(db).assign("other",ids);
        verify(db).bumpUser("other");
    }

    @Test
    void disabledUserCannotUseCachedPermissions() {
        Users user = new Users();
        user.setEnabled(0);
        when(db.find("disabled")).thenReturn(user);
        assertNull(service.access("disabled"));
        verifyNoInteractions(cache);
    }
}
