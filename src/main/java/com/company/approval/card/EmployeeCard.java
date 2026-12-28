package com.company.approval.card;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/** 내 정보 화면의 인사카드. 모든 칸은 비워 둘 수 있다. 이름, 사번, 직위는 관리 화면에서 정하므로 여기에 없다. */
public class EmployeeCard {

    public static final List<String> EMPLOYMENT_TYPES = List.of("정규직", "계약직", "시간제", "인턴");
    private static final String PHONE = "[0-9+() -]{1,20}";

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate hireDate;

    @Size(max = 50, message = "부서는 50자까지 쓸 수 있습니다.")
    private String department;

    @Size(max = 100, message = "담당 업무는 100자까지 쓸 수 있습니다.")
    private String job;

    @Pattern(regexp = "정규직|계약직|시간제|인턴", message = "고용 형태를 다시 골라주세요.")
    private String employmentType;

    @Past(message = "생년월일을 다시 확인해주세요.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate birthDate;

    @Pattern(regexp = "남|여", message = "성별을 다시 골라주세요.")
    private String gender;

    @Pattern(regexp = PHONE, message = "휴대전화는 숫자와 -로 20자까지 입력해주세요.")
    private String phone;

    @Email(message = "이메일 주소를 다시 확인해주세요.")
    @Size(max = 100, message = "이메일은 100자까지 쓸 수 있습니다.")
    private String email;

    @Size(max = 200, message = "주소는 200자까지 쓸 수 있습니다.")
    private String address;

    @Size(max = 50, message = "비상연락처 이름은 50자까지 쓸 수 있습니다.")
    private String emergencyName;

    @Size(max = 20, message = "비상연락처 관계는 20자까지 쓸 수 있습니다.")
    private String emergencyRelation;

    @Pattern(regexp = PHONE, message = "비상연락처 전화번호는 숫자와 -로 20자까지 입력해주세요.")
    private String emergencyPhone;

    @Valid
    @Size(max = 10, message = "학력은 10줄까지 쓸 수 있습니다.")
    private List<CardHistory> educations = new ArrayList<>();

    @Valid
    @Size(max = 10, message = "경력은 10줄까지 쓸 수 있습니다.")
    private List<CardHistory> careers = new ArrayList<>();

    @Valid
    @Size(max = 10, message = "자격증은 10줄까지 쓸 수 있습니다.")
    private List<CardHistory> licenses = new ArrayList<>();

    /** 입력 화면에 적어도 한 줄은 보이게 한다. */
    public void addBlankLines() {
        for (List<CardHistory> lines : List.of(educations, careers, licenses)) {
            if (lines.isEmpty()) {
                lines.add(new CardHistory());
            }
        }
    }

    /** 오늘까지 일한 기간. 입사일이 없거나 아직 입사 전이면 null이다. */
    public String getTenure() {
        LocalDate today = LocalDate.now();
        if (hireDate == null || hireDate.isAfter(today)) {
            return null;
        }
        Period period = Period.between(hireDate, today);
        return period.getYears() == 0 ? period.getMonths() + "개월"
                : period.getYears() + "년 " + period.getMonths() + "개월";
    }

    public LocalDate getHireDate() { return hireDate; }
    public void setHireDate(LocalDate hireDate) { this.hireDate = hireDate; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getJob() { return job; }
    public void setJob(String job) { this.job = job; }

    public String getEmploymentType() { return employmentType; }
    public void setEmploymentType(String employmentType) { this.employmentType = employmentType; }

    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getEmergencyName() { return emergencyName; }
    public void setEmergencyName(String emergencyName) { this.emergencyName = emergencyName; }

    public String getEmergencyRelation() { return emergencyRelation; }
    public void setEmergencyRelation(String emergencyRelation) { this.emergencyRelation = emergencyRelation; }

    public String getEmergencyPhone() { return emergencyPhone; }
    public void setEmergencyPhone(String emergencyPhone) { this.emergencyPhone = emergencyPhone; }

    public List<CardHistory> getEducations() { return educations; }
    public void setEducations(List<CardHistory> educations) { this.educations = educations; }

    public List<CardHistory> getCareers() { return careers; }
    public void setCareers(List<CardHistory> careers) { this.careers = careers; }

    public List<CardHistory> getLicenses() { return licenses; }
    public void setLicenses(List<CardHistory> licenses) { this.licenses = licenses; }
}
