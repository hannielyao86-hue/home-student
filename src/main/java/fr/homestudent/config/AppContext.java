package fr.homestudent.config;

import fr.homestudent.service.AuthService;
import fr.homestudent.service.RegistrationService;
import fr.homestudent.service.ResidenceService;
import fr.homestudent.util.UserSession;

public record AppContext(AuthService authService, RegistrationService registrationService,
                         ResidenceService residenceService, UserSession userSession) {
}
