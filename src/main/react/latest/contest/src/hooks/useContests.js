import { useCallback, useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatError } from "../utils/formatError";

/** 比赛列表加载与刷新，供比赛广场复用。 */
export default function useContests() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const refresh = useCallback(({ silent = false } = {}) => {
    if (!silent) setLoading(true);
    setError("");
    return contestApi.competitions()
      .then((data) => {
        setItems(data || []);
        return data || [];
      })
      .catch((err) => {
        setError(formatError(err, "无法加载比赛列表。"));
        return [];
      })
      .finally(() => {
        if (!silent) setLoading(false);
      });
  }, []);

  useEffect(() => {
    let cancelled = false;
    contestApi.competitions()
      .then((data) => {
        if (!cancelled) setItems(data || []);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err, "无法加载比赛列表。"));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return { items, loading, error, setError, refresh };
}