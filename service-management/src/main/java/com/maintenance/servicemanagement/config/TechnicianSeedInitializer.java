package com.maintenance.servicemanagement.config;

import com.maintenance.servicemanagement.entity.Role;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.entity.User;
import com.maintenance.servicemanagement.repository.TechnicianRepository;
import com.maintenance.servicemanagement.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Idempotently seeds realistic technicians across all 8 maintenance categories.
 * Existing technician records and user accounts are never deleted or overwritten.
 *
 * Linked TECHNICIAN login accounts are only created with BCrypt-hashed passwords
 * when `app.seed.technician-password` (or env var SEED_TECHNICIAN_PASSWORD) is configured.
 */
@Component
public class TechnicianSeedInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TechnicianSeedInitializer.class);

    private record SeedTechnician(
            String name,
            String email,
            String phone,
            String specialization,
            String roleTitle,
            String skills,
            int experienceYears,
            String availability
    ) {}

    private static final List<SeedTechnician> SEED_TECHNICIANS = List.of(
            // 1. Electrical (3)
            new SeedTechnician("Arun Sharma", "electrician.arun@fixit.local", "9848011001", "Electrical",
                    "Electrician", "Fan, light, switchboard, socket, and internal wiring repairs", 6, "AVAILABLE"),
            new SeedTechnician("Karthik Nair", "elec.karthik@fixit.local", "9848011002", "Electrical",
                    "Electrical Maintenance Technician", "Electrical panels, circuit breakers, voltage stabilizers, and power supply maintenance", 8, "AVAILABLE"),
            new SeedTechnician("Suresh Babu", "gen.suresh@fixit.local", "9848011003", "Electrical",
                    "Generator Technician", "DG set servicing, changeover switches, battery banks, and backup generator maintenance", 9, "AVAILABLE"),

            // 2. Plumbing (3)
            new SeedTechnician("Manoj Verma", "plumber.manoj@fixit.local", "9848012001", "Plumbing",
                    "Plumber", "Water leakage detection, pipeline joints, tap and valve replacements", 7, "AVAILABLE"),
            new SeedTechnician("Ramesh Yadav", "sanitary.ramesh@fixit.local", "9848012002", "Plumbing",
                    "Sanitary Technician", "Washroom fixtures, flush tanks, drainage blockage clearing, and sanitation lines", 5, "AVAILABLE"),
            new SeedTechnician("Vijay Reddy", "water.vijay@fixit.local", "9848012003", "Plumbing",
                    "Water Supply Technician", "Overhead tanks, booster pumps, motors, and campus water supply systems", 10, "UNAVAILABLE"),

            // 3. HVAC / Air Conditioning (3)
            new SeedTechnician("Deepak Patel", "ac.deepak@fixit.local", "9848013001", "HVAC",
                    "AC Technician", "Split and window AC installation, gas refilling, coil cleaning, and cooling repairs", 6, "AVAILABLE"),
            new SeedTechnician("Sanjay Gupta", "refrig.sanjay@fixit.local", "9848013002", "HVAC",
                    "Refrigeration Technician", "Commercial refrigerators, water coolers, deep freezers, and compressor servicing", 7, "AVAILABLE"),
            new SeedTechnician("Naveen Joshi", "hvac.naveen@fixit.local", "9848013003", "HVAC",
                    "HVAC Maintenance Technician", "Central air handling units, duct ventilation, thermostats, and cooling tower maintenance", 9, "AVAILABLE"),

            // 4. Civil / Building Maintenance (4)
            new SeedTechnician("Prakash Rao", "civil.prakash@fixit.local", "9848014001", "Civil",
                    "Civil Maintenance Technician", "Wall crack sealing, dampness waterproofing, plastering, and structural repairs", 11, "AVAILABLE"),
            new SeedTechnician("Mohan Das", "carpenter.mohan@fixit.local", "9848014002", "Civil",
                    "Carpenter", "Wooden doors, window frames, locks, hinges, desks, and furniture repairs", 8, "AVAILABLE"),
            new SeedTechnician("Raju Mehta", "painter.raju@fixit.local", "9848014003", "Civil",
                    "Painter", "Interior and exterior wall painting, primer touch-ups, and protective coatings", 5, "AVAILABLE"),
            new SeedTechnician("Harish Kulkarni", "mason.harish@fixit.local", "9848014004", "Civil",
                    "Mason", "Floor tile replacement, grouting, concrete patching, and brickwork masonry", 12, "UNAVAILABLE"),

            // 5. IT Support (4)
            new SeedTechnician("Ananya Iyer", "comp.ananya@fixit.local", "9848015001", "IT Support",
                    "Computer Technician", "Desktop and laptop diagnostics, OS reinstallation, upgrades, and peripheral setup", 4, "AVAILABLE"),
            new SeedTechnician("Rohit Deshmukh", "net.rohit@fixit.local", "9848015002", "IT Support",
                    "Network Technician", "Wi-Fi access points, LAN cabling, routers, switches, and internet connectivity issues", 7, "AVAILABLE"),
            new SeedTechnician("Vikram Singh", "hw.vikram@fixit.local", "9848015003", "IT Support",
                    "Hardware Technician", "Motherboard, RAM, SSD, printer, projector, and server rack hardware maintenance", 6, "AVAILABLE"),
            new SeedTechnician("Priya Menon", "sw.priya@fixit.local", "9848015004", "IT Support",
                    "Software Support Technician", "Application crashes, license activation, antivirus setup, and software configuration", 5, "AVAILABLE"),

            // 6. Cleaning and Sanitation (3)
            new SeedTechnician("Lakshmi Devi", "clean.lakshmi@fixit.local", "9848016001", "Cleaning",
                    "Housekeeping Technician", "Daily sweeping, mopping, dusting, and classroom/office housekeeping", 6, "AVAILABLE"),
            new SeedTechnician("Kavitha Rani", "deepclean.kavitha@fixit.local", "9848016002", "Cleaning",
                    "Deep Cleaning Specialist", "Intensive washroom sanitization, carpet shampooing, and post-repair deep cleaning", 5, "AVAILABLE"),
            new SeedTechnician("Gopal Krishna", "waste.gopal@fixit.local", "9848016003", "Cleaning",
                    "Waste Management Technician", "Waste segregation, bin replacement, disposal schedules, and campus sanitation", 4, "AVAILABLE"),

            // 7. Security and Safety (3)
            new SeedTechnician("Arjun Malhotra", "cctv.arjun@fixit.local", "9848017001", "Security and Safety",
                    "CCTV Technician", "IP/analog CCTV camera installation, DVR/NVR configuration, and feed troubleshooting", 6, "AVAILABLE"),
            new SeedTechnician("Sandeep Choudhary", "fire.sandeep@fixit.local", "9848017002", "Security and Safety",
                    "Fire Safety Technician", "Fire alarm panels, smoke detectors, extinguishers, and hydrant safety inspections", 8, "AVAILABLE"),
            new SeedTechnician("Neha Kapoor", "access.neha@fixit.local", "9848017003", "Security and Safety",
                    "Access Control Technician", "RFID card readers, biometric door locks, turnstiles, and access control logs", 5, "UNAVAILABLE"),

            // 8. General Maintenance (3)
            new SeedTechnician("Mahesh Tiwari", "genmaint.mahesh@fixit.local", "9848018001", "General Maintenance",
                    "General Maintenance Technician", "Multi-skill day-to-day minor repairs, fittings, mounting, and inspections", 7, "AVAILABLE"),
            new SeedTechnician("Dinesh Gowda", "equip.dinesh@fixit.local", "9848018002", "General Maintenance",
                    "Equipment Maintenance Technician", "Office appliances, shredders, dispensers, whiteboards, and lab utility equipment", 8, "AVAILABLE"),
            new SeedTechnician("Ravi Shankar", "facility.ravi@fixit.local", "9848018003", "General Maintenance",
                    "Facility Maintenance Technician", "Preventive facility rounds, signage, lighting schedules, and vendor coordination", 10, "AVAILABLE")
    );

    private final TechnicianRepository technicianRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.technician-password:}")
    private String seedTechnicianPassword;

    public TechnicianSeedInitializer(
            TechnicianRepository technicianRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.technicianRepository = technicianRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean hasSeedPassword = seedTechnicianPassword != null && !seedTechnicianPassword.isBlank();
        int createdCount = 0;

        for (SeedTechnician seed : SEED_TECHNICIANS) {
            String email = seed.email().toLowerCase(Locale.ROOT);
            if (technicianRepository.existsByEmail(email)) {
                continue;
            }

            Technician tech = new Technician();
            tech.setName(seed.name());
            tech.setEmail(email);
            tech.setPhone(seed.phone());
            tech.setSpecialization(seed.specialization());
            tech.setRoleTitle(seed.roleTitle());
            tech.setSkills(seed.skills());
            tech.setExperienceYears(seed.experienceYears());
            tech.setAvailability(seed.availability());

            if (hasSeedPassword) {
                User linkedUser = userRepository.findByEmail(email).orElse(null);
                if (linkedUser == null) {
                    linkedUser = new User();
                    linkedUser.setFullName(seed.name());
                    linkedUser.setEmail(email);
                    linkedUser.setPhone(seed.phone());
                    linkedUser.setPassword(passwordEncoder.encode(seedTechnicianPassword));
                    linkedUser.setRole(Role.TECHNICIAN);
                    linkedUser.setEnabled(true);
                    linkedUser = userRepository.save(linkedUser);
                }
                if (linkedUser.getRole() == Role.TECHNICIAN
                        && technicianRepository.findByUserId(linkedUser.getId()).isEmpty()) {
                    tech.setUser(linkedUser);
                }
            }

            technicianRepository.save(tech);
            createdCount++;
        }

        if (createdCount > 0) {
            log.info("Seeded {} technicians across 8 categories (login accounts created: {}).",
                    createdCount, hasSeedPassword);
        }
    }
}
