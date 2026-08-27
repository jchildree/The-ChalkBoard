import SwiftUI
import PhotosUI

struct InboxScreen: View {
    @StateObject var vm: InboxViewModel
    @State private var showAddPantry = false
    @State private var showAddPaper = false
    @State private var showAddRequest = false
    @State private var showOcrConfirm = false
    @State private var showImagePicker = false

    var body: some View {
        NavigationView {
            List {
                pantrySection
                paperSection
                requestSection
            }
            .navigationTitle("Inbox")
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Menu {
                        Button("Add Pantry Item") { showAddPantry = true }
                        Button("Scan Receipt") { showImagePicker = true }
                        Button("Add Paper") { showAddPaper = true }
                        Button("Add Kid Request") { showAddRequest = true }
                    } label: {
                        Image(systemName: "plus")
                    }
                }
            }
        }
        .sheet(isPresented: $showAddPantry) { AddPantryDialog(vm: vm) }
        .sheet(isPresented: $showAddPaper) { AddPaperDialog(vm: vm) }
        .sheet(isPresented: $showAddRequest) { AddRequestDialog(vm: vm) }
        .sheet(isPresented: $showOcrConfirm) { OcrConfirmDialog(vm: vm) }
        .sheet(isPresented: $showImagePicker) {
            ImagePickerView { data, mediaType in
                showImagePicker = false
                Task { await vm.scanReceipt(imageData: data, mediaType: mediaType) }
            }
        }
        .onChange(of: vm.ocrDraft) { draft in
            if !draft.isEmpty { showOcrConfirm = true }
        }
        .alert("Error", isPresented: Binding(
            get: { vm.error != nil },
            set: { if !$0 { vm.error = nil } }
        )) {
            Button("OK", role: .cancel) { vm.error = nil }
        } message: {
            Text(vm.error ?? "")
        }
    }

    private var pantrySection: some View {
        Section("PANTRY (\(vm.pantryItems.count))") {
            if vm.pantryItems.isEmpty {
                Text("No pantry items").foregroundColor(.secondary)
            }
            ForEach(vm.pantryItems, id: \.id) { item in
                PantryRow(item: item)
            }
        }
    }

    private var paperSection: some View {
        Section("PAPER PILE (\(vm.papers.count))") {
            if vm.papers.isEmpty {
                Text("No papers").foregroundColor(.secondary)
            }
            ForEach(vm.papers, id: \.id) { paper in
                PaperRow(paper: paper)
            }
        }
    }

    private var requestSection: some View {
        Section("KID REQUESTS (\(vm.requests.count))") {
            if vm.requests.isEmpty {
                Text("No requests").foregroundColor(.secondary)
            }
            ForEach(vm.requests, id: \.id) { req in
                RequestRow(request: req, vm: vm)
            }
        }
    }
}

// MARK: - Rows

private struct PantryRow: View {
    let item: PantryItem
    var body: some View {
        HStack {
            Text(item.name)
            Spacer()
            Text(item.quantity).foregroundColor(.secondary)
        }
    }
}

private struct PaperRow: View {
    let paper: Paper
    var body: some View {
        HStack {
            Text(paper.title)
            Spacer()
            Text(paper.kind).foregroundColor(.secondary)
        }
    }
}

private struct RequestRow: View {
    let request: Request
    let vm: InboxViewModel
    var body: some View {
        HStack {
            VStack(alignment: .leading) {
                Text(request.text)
                Text(request.requestedBy).font(.caption).foregroundColor(.secondary)
            }
            Spacer()
            if request.status == "PENDING" {
                HStack(spacing: 8) {
                    Button("Approve") { vm.approveRequest(request) }
                        .buttonStyle(.borderedProminent).controlSize(.small)
                    Button("Decline") { vm.declineRequest(request) }
                        .buttonStyle(.bordered).controlSize(.small)
                }
            } else {
                Text(request.status).font(.caption).foregroundColor(.secondary)
            }
        }
    }
}

// MARK: - Dialogs

private struct AddPantryDialog: View {
    let vm: InboxViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var category = ""
    @State private var quantity = ""

    var body: some View {
        NavigationView {
            Form {
                TextField("Name", text: $name)
                TextField("Category", text: $category)
                TextField("Quantity", text: $quantity)
            }
            .navigationTitle("Add Pantry Item")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") {
                        vm.addPantry(name: name, category: category, quantity: quantity)
                        dismiss()
                    }.disabled(name.isEmpty)
                }
            }
        }
    }
}

private struct AddPaperDialog: View {
    let vm: InboxViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var title = ""
    @State private var kind = "receipt"

    var body: some View {
        NavigationView {
            Form {
                TextField("Title", text: $title)
                Picker("Kind", selection: $kind) {
                    Text("Receipt").tag("receipt")
                    Text("Document").tag("document")
                    Text("Note").tag("note")
                }
            }
            .navigationTitle("Add Paper")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") {
                        vm.addPaper(title: title, kind: kind)
                        dismiss()
                    }.disabled(title.isEmpty)
                }
            }
        }
    }
}

private struct AddRequestDialog: View {
    let vm: InboxViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var text = ""
    @State private var requestedBy = ""

    var body: some View {
        NavigationView {
            Form {
                TextField("Request", text: $text)
                TextField("Requested by", text: $requestedBy)
            }
            .navigationTitle("Add Request")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") {
                        vm.addRequest(text: text, requestedBy: requestedBy)
                        dismiss()
                    }.disabled(text.isEmpty)
                }
            }
        }
    }
}

private struct OcrConfirmDialog: View {
    let vm: InboxViewModel
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationView {
            List(vm.ocrDraft, id: \.name) { item in
                HStack {
                    Text(item.name)
                    Spacer()
                    Text("\(item.quantity) \(item.unit)").foregroundColor(.secondary)
                }
            }
            .navigationTitle("Confirm Items")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        vm.ocrDraft = []
                        dismiss()
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Restock") {
                        vm.restockFromDraft()
                        dismiss()
                    }
                }
            }
        }
    }
}

// MARK: - Image picker

struct ImagePickerView: UIViewControllerRepresentable {
    let onPick: (Data, String) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(onPick: onPick) }

    func makeUIViewController(context: Context) -> UIViewController {
        if UIImagePickerController.isSourceTypeAvailable(.camera) {
            let picker = UIImagePickerController()
            picker.sourceType = .photoLibrary
            picker.delegate = context.coordinator
            return picker
        } else {
            var config = PHPickerConfiguration()
            config.filter = .images
            config.selectionLimit = 1
            let picker = PHPickerViewController(configuration: config)
            picker.delegate = context.coordinator
            return picker
        }
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate, PHPickerViewControllerDelegate {
        let onPick: (Data, String) -> Void
        init(onPick: @escaping (Data, String) -> Void) { self.onPick = onPick }

        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            picker.dismiss(animated: true)
            if let image = info[.originalImage] as? UIImage,
               let data = image.jpegData(compressionQuality: 0.8) {
                onPick(data, "image/jpeg")
            }
        }

        func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
            picker.dismiss(animated: true)
            guard let provider = results.first?.itemProvider,
                  provider.canLoadObject(ofClass: UIImage.self) else { return }
            provider.loadObject(ofClass: UIImage.self) { [weak self] obj, _ in
                if let image = obj as? UIImage,
                   let data = image.jpegData(compressionQuality: 0.8) {
                    DispatchQueue.main.async { self?.onPick(data, "image/jpeg") }
                }
            }
        }
    }
}
