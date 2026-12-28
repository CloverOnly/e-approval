package com.company.approval.document;

import com.company.approval.accounting.AccountKind;
import com.company.approval.accounting.AccountService;
import com.company.approval.common.BusinessException;
import com.company.approval.leave.LeaveForm;
import com.company.approval.leave.LeaveService;
import com.company.approval.paper.PaperService;
import com.company.approval.user.User;
import com.company.approval.vendor.VendorService;
import jakarta.validation.groups.Default;
import java.security.Principal;
import java.time.Year;
import java.util.List;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 문서 6종의 본인 목록과 작성 화면. 종류는 주소의 {type}으로 구분한다. */
@Controller
@RequestMapping("/documents/{type:trip|leave|purchase|deposit|payment|transfer}")
public class DocumentFormController {

    private final DocumentService documentService;
    private final PaperService paperService;
    private final AccountService accountService;
    private final VendorService vendorService;
    private final LeaveService leaveService;

    public DocumentFormController(DocumentService documentService, PaperService paperService,
                                  AccountService accountService, VendorService vendorService, LeaveService leaveService) {
        this.documentService = documentService;
        this.paperService = paperService;
        this.accountService = accountService;
        this.vendorService = vendorService;
        this.leaveService = leaveService;
    }

    /** 요청마다 먼저 실행된다. 종류에 맞는 폼을 만들어 두면 Spring이 여기에 입력값을 채운다. */
    @ModelAttribute("form")
    public DocumentForm form(@PathVariable DocumentType type) {
        return documentService.emptyForm(type);
    }

    /** 빈칸으로 보낸 글자는 null로 바꿔 "입력하지 않음"을 한 가지로 다룬다. */
    @InitBinder
    public void trimBlank(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    /** 왼쪽 메뉴에서 종류를 고르면 본인이 쓴 문서부터 보여준다. */
    @GetMapping
    public String myList(@PathVariable DocumentType type, @ModelAttribute("search") DocumentSearch search,
                         BindingResult ignored, @ModelAttribute(name = "me", binding = false) User me, Model model) {
        search.setType(type);   // 주소 뒤에 다른 type이 붙어 와도 메뉴에서 고른 종류를 쓴다
        model.addAttribute("result", documentService.searchMine(me.getLoginId(), search));
        model.addAttribute("type", type);
        if (type == DocumentType.LEAVE) {
            int year = Year.now().getValue();
            LeaveForm balance = leaveService.emptyForm();
            leaveService.fillBalance(me.getId(), year, balance);
            model.addAttribute("leaveYear", year);
            model.addAttribute("leaveBalance", balance);
        }
        return "document/my-list";
    }

    @GetMapping("/new")
    public String newForm(@PathVariable DocumentType type, Model model) {
        return showForm(type, null, documentService.newForm(type), model);
    }

    @GetMapping("/{id:\\d+}/edit")
    public String edit(@PathVariable DocumentType type, @PathVariable Long id, Principal principal, Model model) {
        DocumentView view = documentService.viewForEdit(principal.getName(), type, id);
        addSaved(view, model);
        return showForm(type, id, view.form(), model);
    }

    @PostMapping(params = "action=save")
    public String save(@PathVariable DocumentType type, @RequestParam(required = false) Long id,
                       @Validated @ModelAttribute("form") DocumentForm form, BindingResult errors,
                       @RequestParam(required = false) List<MultipartFile> photos,
                       Principal principal, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                Long savedId = documentService.saveDraft(principal.getName(), type, id, form, photos);
                redirect.addFlashAttribute("message", "임시저장했습니다. 아직 결재를 올리지 않았습니다.");
                return "redirect:/documents/" + type.getPath() + "/" + savedId + "/edit";
            } catch (BusinessException e) {
                errors.reject("business", e.getMessage());
            }
        }
        return showFormAgain(type, id, form, principal, model);
    }

    @PostMapping(params = "action=submit")
    public String submit(@PathVariable DocumentType type, @RequestParam(required = false) Long id,
                         @Validated({Default.class, OnSubmit.class}) @ModelAttribute("form") DocumentForm form,
                         BindingResult errors, @RequestParam(required = false) List<MultipartFile> photos,
                         Principal principal, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                Long savedId = documentService.submit(principal.getName(), type, id, form, photos);
                redirect.addFlashAttribute("message", "결재를 올렸습니다.");
                return "redirect:/documents/" + savedId;
            } catch (BusinessException e) {
                errors.reject("business", e.getMessage());
            }
        }
        return showFormAgain(type, id, form, principal, model);
    }

    /** 입력하는 동안 화면이 이 주소를 불러 A4 모습만 다시 그린다. 저장하지 않으므로 오류가 있어도 보여준다. */
    @PostMapping("/preview")
    public String preview(@PathVariable DocumentType type, @RequestParam(required = false) Long id,
                          @ModelAttribute("form") DocumentForm form, BindingResult errors,
                          Principal principal, Model model) {
        model.addAttribute("paper",
                paperService.forScreen(documentService.preview(principal.getName(), type, id, form)));
        return "paper/paper :: screen";
    }

    private String showFormAgain(DocumentType type, Long id, DocumentForm form, Principal principal, Model model) {
        if (id != null) {
            // 고치는 동안 다른 창에서 이미 상신했다면 여기서 문서함으로 돌아간다
            int version = form.getVersion();
            addSaved(documentService.viewForEdit(principal.getName(), type, id), model);
            form.setVersion(version);
        }
        return showForm(type, id, form, model);
    }

    private void addSaved(DocumentView view, Model model) {
        model.addAttribute("document", view.document());
        model.addAttribute("savedPhotos", view.photos());
        model.addAttribute("decision", view.decision());
    }

    private String showForm(DocumentType type, Long id, DocumentForm form, Model model) {
        form.addBlankLine();
        model.addAttribute("form", form);
        model.addAttribute("type", type);
        model.addAttribute("documentId", id);
        model.addAttribute("accounts", accountService.findAll(AccountKind.ACCOUNT));
        model.addAttribute("counterAccounts", accountService.findAll(AccountKind.COUNTER));
        model.addAttribute("vendorNames", vendorService.findNames());
        return "document/form";
    }
}
