import { useLocation, useNavigate } from "react-router-dom";

interface ProductNavigationState {
  listSearch?: string;
  previous?: "list" | "details";
}

export function useProductNavigation(editingProductId?: number) {
  const navigate = useNavigate();
  const { state } = useLocation();
  const { listSearch, previous } = (state ?? {}) as ProductNavigationState;
  const search = typeof listSearch === "string" && listSearch.startsWith("?") ? listSearch : "";
  const editing = editingProductId !== undefined;
  const hasPreviousView = previous === (editing ? "details" : "list");

  function goBack() {
    if (hasPreviousView) navigate(-1);
    else if (editing) navigate(`/products/${editingProductId}`, { replace: true, state: { listSearch: search } });
    else navigate({ pathname: "/products", search }, { replace: true });
  }

  function edit(id: number) {
    navigate(`/products/${id}/edit`, { state: { listSearch: search, previous: "details" } });
  }

  function showSaved(id: number) {
    if (editing && hasPreviousView) navigate(-1);
    else navigate(`/products/${id}`, {
      replace: true,
      state: { listSearch: search, previous: !editing && hasPreviousView ? "list" : undefined },
    });
  }

  return { goBack, edit, showSaved, backLabel: editing ? "Wróć do szczegółów produktu" : "Wróć do listy produktów" };
}
