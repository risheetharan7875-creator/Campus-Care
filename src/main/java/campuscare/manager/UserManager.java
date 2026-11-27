package campuscare.manager;

import campuscare.exception.StorageException;
import campuscare.exception.ValidationException;
import campuscare.model.Administrator;
import campuscare.model.MaintenanceStaff;
import campuscare.model.Student;
import campuscare.model.User;
import campuscare.service.InputValidator;
import campuscare.SecurityUtil;
import java.security.GeneralSecurityException;
import java.util.Locale;

/**
 * Owns the {@link User} array and its explicit counter.
 *
 * <p>All add, search and update operations use loops over indices
 * {@code 0..userCount-1}. The manager never speaks HTTP.</p>
 */
public class UserManager {

    /** Maximum number of stored users (D-05). */
    public static final int USER_CAPACITY = 200;

    private final FileManager fileManager;
    private final User[] users = new User[USER_CAPACITY];
    private int userCount = 0;

    /**
     * @param fileManager file persistence helper
     */
    public UserManager(FileManager fileManager) {
        this.fileManager = fileManager;
    }

    /**
     * Loads users from disk. Malformed lines are skipped and logged.
     *
     * @throws StorageException when the file cannot be read
     */
    public void loadAll() throws StorageException {
        String[] lines = fileManager.readLines(FileManager.USERS_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] fields = FileManager.splitFields(lines[i]);
            if (fields.length != 9) {
                fileManager.log("WARN", "Skipped corrupt users.txt line " + (i + 1) + ".");
                continue;
            }
            try {
                User user = parseUser(fields);
                if (findByUserId(user.getUserId()) != null) {
                    fileManager.log("WARN", "Skipped duplicate user ID in users.txt.");
                    continue;
                }
                addUser(user);
            } catch (ValidationException | IllegalArgumentException exception) {
                fileManager.log("WARN", "Skipped corrupt users.txt line " + (i + 1) + ".");
            }
        }
    }

    /**
     * Registers a student with a hashed password.
     *
     * @param fullName display name
     * @param email login email
     * @param password plain-text password
     * @param matricNumber student matric number
     * @param residentialCollege residential college
     * @return the created student
     * @throws ValidationException when a field is invalid or duplicated
     * @throws StorageException when storage or hashing fails
     */
    public Student addStudent(String fullName, String email, String password,
            String matricNumber, String residentialCollege)
            throws ValidationException, StorageException {
        String name = InputValidator.requireName(fullName);
        String login = InputValidator.requireEmail(email);
        String secret = InputValidator.requirePassword(password);
        String matric = InputValidator.requireMatric(matricNumber);
        String college = InputValidator.requireLength(
                residentialCollege, "residentialCollege", 1, 100);

        if (findByEmail(login) != null) {
            throw new ValidationException("Email is already registered.", "email");
        }
        if (findByMatric(matric) != null) {
            throw new ValidationException("Matric number is already registered.", "matricNumber");
        }

        String id = generateUserId("STU");
        String salt = SecurityUtil.generateSalt();
        Student student = new Student(id, name, login, secureHash(secret, salt),
                salt, true, matric, college);
        addUser(student);
        saveAll();
        return student;
    }

    /**
     * Creates a maintenance staff account for an administrator.
     *
     * @param fullName display name
     * @param email login email
     * @param password plain-text password
     * @param specialty maintenance specialty
     * @param maxConcurrent maximum active assignments
     * @return the created staff member
     * @throws ValidationException when a field is invalid or duplicated
     * @throws StorageException when storage or hashing fails
     */
    public MaintenanceStaff addMaintenanceStaff(String fullName, String email, String password,
            String specialty, int maxConcurrent) throws ValidationException, StorageException {
        String name = InputValidator.requireName(fullName);
        String login = InputValidator.requireEmail(email);
        String secret = InputValidator.requirePassword(password);
        String area = InputValidator.requireLength(specialty, "specialty", 2, 100);
        if (maxConcurrent < 1 || maxConcurrent > 10) {
            throw new ValidationException("maxConcurrent must be 1 to 10.", "maxConcurrent");
        }
        if (findByEmail(login) != null) {
            throw new ValidationException("Email is already registered.", "email");
        }

        String id = generateUserId("STF");
        String salt = SecurityUtil.generateSalt();
        MaintenanceStaff staff = new MaintenanceStaff(id, name, login,
                secureHash(secret, salt), salt, true, area, maxConcurrent);
        addUser(staff);
        saveAll();
        return staff;
    }

    /**
     * Creates an administrator account.
     *
     * @param fullName display name
     * @param email login email
     * @param password plain-text password
     * @param department responsible department
     * @param clearanceLevel clearance level
     * @return the created administrator
     * @throws ValidationException when a field is invalid or duplicated
     * @throws StorageException when storage or hashing fails
     */
    public Administrator addAdministrator(String fullName, String email, String password,
            String department, int clearanceLevel) throws ValidationException, StorageException {
        String name = InputValidator.requireName(fullName);
        String login = InputValidator.requireEmail(email);
        String secret = InputValidator.requirePassword(password);
        String area = InputValidator.requireLength(department, "department", 2, 100);
        if (clearanceLevel < 1 || clearanceLevel > 5) {
            throw new ValidationException("clearanceLevel must be 1 to 5.", "clearanceLevel");
        }
        if (findByEmail(login) != null) {
            throw new ValidationException("Email is already registered.", "email");
        }

        String id = generateUserId("ADM");
        String salt = SecurityUtil.generateSalt();
        Administrator admin = new Administrator(id, name, login,
                secureHash(secret, salt), salt, true, area, clearanceLevel);
        addUser(admin);
        saveAll();
        return admin;
    }

    /**
     * Finds a user by exact ID.
     *
     * @param userId user ID
     * @return matching user, or null
     */
    public User findByUserId(String userId) {
        for (int i = 0; i < userCount; i++) {
            if (users[i].getUserId().equals(userId)) {
                return users[i];
            }
        }
        return null;
    }

    /**
     * Finds a user by email, ignoring case.
     *
     * @param email login email
     * @return matching user, or null
     */
    public User findByEmail(String email) {
        for (int i = 0; i < userCount; i++) {
            if (users[i].getEmail().equalsIgnoreCase(email)) {
                return users[i];
            }
        }
        return null;
    }

    /**
     * Finds a student by matric number.
     *
     * @param matricNumber matric number
     * @return matching student, or null
     */
    public Student findByMatric(String matricNumber) {
        for (int i = 0; i < userCount; i++) {
            if (users[i] instanceof Student) {
                Student student = (Student) users[i];
                if (student.getMatricNumber().equals(matricNumber)) {
                    return student;
                }
            }
        }
        return null;
    }

    /**
     * Activates or deactivates a user.
     *
     * @param userId user ID
     * @param active new active flag
     * @throws ValidationException when the user is missing
     * @throws StorageException when saving fails
     */
    public void setActive(String userId, boolean active)
            throws ValidationException, StorageException {
        User user = findByUserId(userId);
        if (user == null) {
            throw new ValidationException("User not found.", "userId");
        }
        user.setActive(active);
        saveAll();
    }

    /**
     * Returns a copy of the valid user elements.
     *
     * @return user array copy
     */
    public User[] getAll() {
        User[] result = new User[userCount];
        for (int i = 0; i < userCount; i++) {
            result[i] = users[i];
        }
        return result;
    }

    /** @return number of valid users */
    public int getUserCount() {
        return userCount;
    }

    /**
     * Writes all users back to disk.
     *
     * @throws StorageException when saving fails
     */
    public void saveAll() throws StorageException {
        String[] lines = new String[userCount];
        for (int i = 0; i < userCount; i++) {
            lines[i] = serialize(users[i]);
        }
        fileManager.saveLines(FileManager.USERS_FILE, lines);
    }

    /**
     * Parses one user line into the correct subclass.
     *
     * @param fields nine decoded fields
     * @return parsed user
     * @throws ValidationException when role or fields are invalid
     */
    private User parseUser(String[] fields) throws ValidationException {
        String role = InputValidator.requireRole(fields[0]);
        String id = fields[1];
        String name = InputValidator.requireName(fields[2]);
        String email = InputValidator.requireEmail(fields[3]);
        String hash = fields[4];
        String salt = fields[5];
        boolean active = Boolean.parseBoolean(fields[6]);

        if (!InputValidator.isValidId(id, rolePrefix(role)) || hash.isEmpty() || salt.isEmpty()) {
            throw new ValidationException("Invalid stored user identity.", "userId");
        }

        if (User.ROLE_STUDENT.equals(role)) {
            String matric = InputValidator.requireMatric(fields[7]);
            String college = InputValidator.requireLength(fields[8], "residentialCollege", 1, 100);
            return new Student(id, name, email, hash, salt, active, matric, college);
        }
        if (User.ROLE_MAINTENANCE_STAFF.equals(role)) {
            String specialty = InputValidator.requireLength(fields[7], "specialty", 2, 100);
            int max = parseStoredNumber(fields[8], 1, 10);
            return new MaintenanceStaff(id, name, email, hash, salt, active, specialty, max);
        }
        String department = InputValidator.requireLength(fields[7], "department", 2, 100);
        int clearance = parseStoredNumber(fields[8], 1, 5);
        return new Administrator(id, name, email, hash, salt, active, department, clearance);
    }

    /**
     * Maps a role to its ID prefix.
     *
     * @param role fixed role name
     * @return ID prefix
     */
    private String rolePrefix(String role) {
        if (User.ROLE_STUDENT.equals(role)) {
            return "STU";
        }
        if (User.ROLE_MAINTENANCE_STAFF.equals(role)) {
            return "STF";
        }
        return "ADM";
    }

    /**
     * Parses a bounded integer from a stored user field.
     *
     * @param value stored text
     * @param min allowed minimum
     * @param max allowed maximum
     * @return parsed value
     * @throws ValidationException when the text is not an in-range integer
     */
    private int parseStoredNumber(String value, int min, int max) throws ValidationException {
        int parsed;
        try {
            parsed = Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new ValidationException("Invalid stored number.", "value");
        }
        if (parsed < min || parsed > max) {
            throw new ValidationException("Stored number is out of range.", "value");
        }
        return parsed;
    }

    /**
     * Serialises one user into the documented line format.
     *
     * @param user user to serialise
     * @return escaped line
     */
    private String serialize(User user) {
        StringBuilder line = new StringBuilder();
        line.append(FileManager.escapeField(user.getRole())).append('|');
        line.append(FileManager.escapeField(user.getUserId())).append('|');
        line.append(FileManager.escapeField(user.getFullName())).append('|');
        line.append(FileManager.escapeField(user.getEmail())).append('|');
        line.append(FileManager.escapeField(user.getPasswordHash())).append('|');
        line.append(FileManager.escapeField(user.getSalt())).append('|');
        line.append(user.isActive()).append('|');
        if (user instanceof Student) {
            Student student = (Student) user;
            line.append(FileManager.escapeField(student.getMatricNumber())).append('|');
            line.append(FileManager.escapeField(student.getResidentialCollege()));
        } else if (user instanceof MaintenanceStaff) {
            MaintenanceStaff staff = (MaintenanceStaff) user;
            line.append(FileManager.escapeField(staff.getSpecialty())).append('|');
            line.append(staff.getMaxConcurrent());
        } else if (user instanceof Administrator) {
            Administrator admin = (Administrator) user;
            line.append(FileManager.escapeField(admin.getDepartment())).append('|');
            line.append(admin.getClearanceLevel());
        }
        return line.toString();
    }

    /**
     * Finds the first unused sequential ID for a prefix.
     *
     * @param prefix ID prefix
     * @return unused ID
     * @throws StorageException when all slots are used
     */
    private String generateUserId(String prefix) throws StorageException {
        for (int number = 1; number <= USER_CAPACITY; number++) {
            String candidate = prefix + String.format(Locale.ROOT, "%04d", number);
            boolean duplicate = false;
            for (int i = 0; i < userCount; i++) {
                if (candidate.equals(users[i].getUserId())) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                return candidate;
            }
        }
        throw new StorageException("User capacity is full.");
    }

    /**
     * Hashes a password and translates crypto failure into a storage error.
     *
     * @param password plain-text password
     * @param salt hex salt
     * @return hex hash
     * @throws StorageException when hashing fails
     */
    private String secureHash(String password, String salt) throws StorageException {
        try {
            return SecurityUtil.hashPassword(password, salt);
        } catch (GeneralSecurityException exception) {
            throw new StorageException("Could not secure password.", exception);
        }
    }

    /**
     * Inserts a user after a duplicate-ID loop and capacity check.
     *
     * @param user user to insert
     * @throws StorageException when the array is full
     * @throws ValidationException when the ID already exists
     */
    private void addUser(User user) throws StorageException, ValidationException {
        for (int i = 0; i < userCount; i++) {
            if (users[i].getUserId().equals(user.getUserId())) {
                throw new ValidationException("User ID already exists.", "userId");
            }
        }
        if (userCount == USER_CAPACITY) {
            throw new StorageException("User capacity is full.");
        }
        users[userCount] = user;
        userCount++;
    }
}
