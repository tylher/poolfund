package com.poolfund.user.support;

import com.poolfund.user.enums.Role;
import com.poolfund.user.model.User;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

public class TestUsers {

    private TestUsers(){};

    public static User withId(){
        User user = new User();
        user.setEmail("ada@example.com");
        user.setFullName("Ada Obi");
        user.setPhoneNumber("+2348000000000");
        user.setPasswordHash("Hash");
        user.setRole(Role.MEMBER);
        ReflectionTestUtils.setField(user,"id", UUID.randomUUID());

        return user;
    }
}
